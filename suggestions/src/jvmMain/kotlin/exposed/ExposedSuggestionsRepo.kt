package dev.inmo.plagubot.suggestionsbot.suggestions.exposed

import com.benasher44.uuid.uuid4
import korlibs.time.DateTime
import dev.inmo.micro_utils.repos.UpdatedValuePair
import dev.inmo.micro_utils.repos.exposed.AbstractExposedCRUDRepo
import dev.inmo.micro_utils.repos.exposed.initTable
import dev.inmo.plagubot.suggestionsbot.suggestions.exposed.ExposedStatusesRepo.Companion.statusType
import dev.inmo.plagubot.suggestionsbot.suggestions.models.*
import dev.inmo.plagubot.suggestionsbot.suggestions.repo.SuggestionsRepo
import dev.inmo.tgbotapi.types.*
import kotlinx.coroutines.flow.*
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.statements.InsertStatement
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Stores suggestion records alongside separate tables for message references and status histories.
 *
 * The inherited CRUD operations write the suggestion row before the after-create or after-update hook opens
 * a transaction for that suggestion's status and content.
 *
 * @property database Database shared by the suggestions, content, and status tables.
 */
class ExposedSuggestionsRepo(
    override val database: Database
) : SuggestionsRepo, AbstractExposedCRUDRepo<RegisteredSuggestion, SuggestionId, NewSuggestion>(
    tableName = "suggestions"
) {
    /** Suggestion identifier referenced by the content and status tables. */
    val idColumn = text("id")

    /** Numeric Telegram user ID of the author. */
    val userIdColumn = long("user_id")

    /** Anonymity preference supplied by the author. */
    val isAnonymousColumn = bool("anonymous")

    /** Initializes the message reference table on first use. */
    private val contentRepo by lazy {
        ExposedContentInfoRepo(
            database,
            idColumn
        )
    }

    /** Initializes the status history table on first use. */
    private val statusesRepo by lazy {
        ExposedStatusesRepo(
            database,
            idColumn
        )
    }

    /** Enforces one suggestion row per ID. */
    override val primaryKey: PrimaryKey = PrimaryKey(idColumn)

    /** Matches a suggestion row by its ID. */
    override val selectById: (SuggestionId) -> Op<Boolean> = { idColumn.eq(it.string) }

    /** Matches suggestion rows whose IDs are in the supplied list. */
    override val selectByIds: (List<SuggestionId>) -> Op<Boolean> = { idColumn.inList(it.map { it.string }) }

    /** Reads the stored identifier as a [SuggestionId]. */
    override val ResultRow.asId: SuggestionId
        get() = SuggestionId(get(idColumn))

    /**
     * Loads a suggestion with the latest status by timestamp and its message references in database result order.
     *
     * @throws IllegalStateException If the suggestion has no recorded status.
     */
    override val ResultRow.asObject: RegisteredSuggestion
        get() {
            val id = asId
            return RegisteredSuggestion(
                id,
                with(statusesRepo) {
                    selectAll().where {
                        suggestionIdColumn.eq(id.string)
                    }.orderBy(
                        dateTimeColumn,
                        SortOrder.DESC
                    ).limit(1).firstOrNull() ?.asObject
                } ?: error("Unable to take any status for the suggestion $id"),
                UserId(RawChatId(get(userIdColumn))),
                get(isAnonymousColumn),
                with(contentRepo) {
                    selectAll().where { suggestionIdColumn.eq(id.string) }.map {
                        it.asObject
                    }
                }
            )
        }

    /** Publishes the snapshots collected before deletion to [removedPostsFlow]. */
    private val _removedPostsFlow = MutableSharedFlow<RegisteredSuggestion>()

    /** Streams pre-deletion suggestion snapshots to active collectors after the delete transaction returns. */
    override val removedPostsFlow: Flow<RegisteredSuggestion> = _removedPostsFlow.asSharedFlow()

    init {
        initTable()
    }

    /**
     * Maps an inserted row to a registered suggestion using any stored content and the latest stored status.
     * The status from [value] supplies the initial status when no history has been recorded yet.
     */
    override fun InsertStatement<Number>.asObject(value: NewSuggestion): RegisteredSuggestion {
        val id = SuggestionId(get(idColumn))

        return RegisteredSuggestion(
            id,
            with(statusesRepo) {
                selectAll().where {
                    suggestionIdColumn.eq(id.string)
                }.orderBy(
                    dateTimeColumn,
                    SortOrder.DESC
                ).limit(1).firstOrNull() ?.asObject
            } ?: value.status,
            UserId(RawChatId(get(userIdColumn))),
            get(isAnonymousColumn),
            with(contentRepo) {
                selectAll().where { suggestionIdColumn.eq(id.string) }.map {
                    it.asObject
                }
            }
        )
    }

    /** Generates a random UUID and writes it to the insert builder as the suggestion ID. */
    override fun createAndInsertId(value: NewSuggestion, it: UpdateBuilder<Int>): SuggestionId {
        val id = SuggestionId(uuid4().toString())
        it[idColumn] = id.string
        return id
    }

    /** Copies the author ID and anonymity preference from [value] into the suggestion row builder. */
    override fun update(id: SuggestionId?, value: NewSuggestion, it: UpdateBuilder<Int>) {
        it[userIdColumn] = value.user.chatId.long
        it[isAnonymousColumn] = value.isAnonymous
    }

    /**
     * Inserts [status] in the caller's transaction if its type differs from the newest entry by timestamp
     * or if the history is empty.
     */
    private fun updateStatusWithoutTransaction(suggestionId: SuggestionId, status: SuggestionStatus) {
        with(statusesRepo) {
            val latestStatus = selectAll().where {
                suggestionIdColumn.eq(suggestionId.string)
            }.orderBy(dateTimeColumn, SortOrder.DESC).limit(1).firstOrNull() ?.asObject
            if (latestStatus ?.statusType() != status.statusType()) {
                insert {
                    it[suggestionIdColumn] = suggestionId.string
                    it[dateTimeColumn] = status.dateTime.unixMillis
                    it[reviewerIdColumn] = (status as? SuggestionStatus.Reviewed) ?.reviewerId ?.chatId ?.long
                    it[statusTypeColumn] = status.statusType()
                }
            }
        }
    }

    /** Replaces all stored content rows for [post] in the caller's transaction. */
    private fun updateContentWithoutTransaction(post: RegisteredSuggestion) {
        with(contentRepo) {
            deleteWhere { suggestionIdColumn.eq(post.id.string) }
            post.content.forEach { contentInfo ->
                insert {
                    it[suggestionIdColumn] = post.id.string
                    it[chatIdColumn] = contentInfo.messageMetaInfo.chatId.chatId.long
                    it[threadIdColumn] = contentInfo.messageMetaInfo.chatId.threadId ?.long
                    it[messageIdColumn] = contentInfo.messageMetaInfo.messageId.long
                    it[groupColumn] = contentInfo.messageMetaInfo.group ?.string
                    it[orderColumn] = contentInfo.order
                }
            }
        }
    }

    /**
     * Saves the initial status and submitted message references for each inserted suggestion in a follow-up transaction.
     *
     * @param values Pairs of the submitted input and the mapped suggestion row.
     * @return Registered suggestions carrying the submitted content.
     */
    override suspend fun onAfterCreate(values: List<Pair<NewSuggestion, RegisteredSuggestion>>): List<RegisteredSuggestion> {
        return values.map {
            val actual = it.second.copy(content = it.first.content)
            transaction(database) {
                updateStatusWithoutTransaction(actual.id, actual.status)
                updateContentWithoutTransaction(actual)
            }
            actual
        }
    }

    /**
     * Replaces content in a follow-up transaction for each updated suggestion. The history check uses the status
     * from the reloaded record.
     *
     * @param value Pairs of the submitted input and the reloaded suggestion.
     * @return Reloaded suggestions carrying the submitted content.
     */
    override suspend fun onAfterUpdate(value: List<UpdatedValuePair<NewSuggestion, RegisteredSuggestion>>): List<RegisteredSuggestion> {
        return value.map {
            val actual = it.second.copy(content = it.first.content)
            transaction(database) {
                updateStatusWithoutTransaction(actual.id, actual.status)
                updateContentWithoutTransaction(actual)
            }
            actual
        }
    }

    /**
     * Loads snapshots for the matched [ids] and deletes their suggestion and content rows. The history table's
     * foreign key cascades deletion to the status entries. Emits deleted IDs and snapshots after the transaction.
     */
    override suspend fun deleteById(ids: List<SuggestionId>) {
        onBeforeDelete(ids)
        val suggestions = ids.mapNotNull {
            getById(it)
        }.associateBy { it.id }
        val existsIds = suggestions.keys.toList()
        transaction(db = database) {
            val deleted = deleteWhere {
                selectByIds(existsIds)
            }
            with(contentRepo) {
                deleteWhere {
                    suggestionIdColumn.inList(existsIds.map { it.string })
                }
            }
            if (deleted == existsIds.size) {
                existsIds
            } else {
                existsIds.filter {
                    selectAll().where { selectById(it) }.limit(1).none()
                }
            }
        }.forEach {
            _deletedObjectsIdsFlow.emit(it)
            _removedPostsFlow.emit(suggestions[it] ?: return@forEach)
        }
    }

    /**
     * Records [status] when its type differs from the latest history entry's type or when history is empty.
     * Reloads [suggestionId] in the same transaction and emits any returned suggestion to the update flow.
     * A missing suggestion ID may cause a foreign key violation during the status insert.
     *
     * @return The reloaded suggestion, or `null` when the transaction finds no suggestion row to reload.
     */
    override suspend fun updateStatus(
        suggestionId: SuggestionId,
        status: SuggestionStatus
    ): RegisteredSuggestion? = transaction(database) {
        updateStatusWithoutTransaction(suggestionId, status)
        selectAll().where { selectById(suggestionId) }.limit(1).firstOrNull() ?.asObject
    } ?.also {
        _updatedObjectsFlow.emit(it)
    }

    /**
     * Matches a stored source message by its chat ID, optional thread ID, and [messageId].
     *
     * @return One matching suggestion ID, or `null` when no content row matches.
     */
    override suspend fun getIdByChatAndMessage(chatId: IdChatIdentifier, messageId: MessageId): SuggestionId? {
        return transaction(database) {
            with(contentRepo) {
                selectAll().where {
                    chatIdColumn.eq(chatId.chatId.long)
                        .and(chatId.threadId ?.let { threadIdColumn.eq(it.long) } ?: threadIdColumn.isNull())
                        .and(messageIdColumn.eq(messageId.long))
                }.limit(1).firstOrNull() ?.get(suggestionIdColumn)
            } ?.let(::SuggestionId)
        }
    }

    /**
     * Reads a message reference for [suggestionId], with the database selecting a row when several match.
     *
     * @return One matching content entry, or `null` when no rows match.
     */
    override suspend fun getFirstMessageInfo(suggestionId: SuggestionId): SuggestionContentInfo? = transaction(database) {
        with(contentRepo) {
            selectAll().where { suggestionIdColumn.eq(suggestionId.string) }.limit(1).firstOrNull() ?.asObject
        }
    }

    /**
     * Reads the recorded status history of [suggestionId].
     *
     * @return Stored entries in ascending order of [SuggestionStatus.dateTime].
     */
    override suspend fun getSuggestionStatusesHistory(
        suggestionId: SuggestionId
    ): List<SuggestionStatus> = transaction(database) {
        with (statusesRepo) {
            selectAll().where { suggestionIdColumn.eq(suggestionId.string) }.map { it.asObject }
        }
    }.sortedBy {
        it.dateTime
    }

    /** Checks the histories of [userid]'s stored suggestions for a [SuggestionStatus.Banned] entry. */
    override suspend fun isUserHaveBannedSuggestions(userid: UserId): Boolean = transaction(database) {
        selectAll().where {
            userIdColumn.eq(userid.chatId.long).and(
                idColumn.inSubQuery(
                    with(statusesRepo) {
                        select(suggestionIdColumn).where {
                            statusTypeColumn.eq(
                                SuggestionStatus.Banned::class.statusType()
                            )
                        }
                    }
                )
            )
        }.limit(1).count() > 0
    }
}
