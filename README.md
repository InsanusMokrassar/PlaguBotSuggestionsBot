# PlaguBot Suggestions Bot

A Telegram bot for collecting suggestions in private messages, reviewing them in a moderation chat, and publishing accepted posts.

## Run locally

Use JDK 17, a Telegram bot token, and a PostgreSQL database. For local development, the included Compose file starts PostgreSQL on host port 8093, matching the sample configuration. Run it from the repository root.

```sh
docker compose -f runner/docker-compose.yml up -d
```

Copy the sample to a local configuration file.

```sh
cp runner/sample.config.json runner/local.config.json
```

Set `botToken`, configure `database` for your PostgreSQL instance, and keep the `plugins` entries from the sample. Replace the placeholder chat IDs with your own. [Sample configuration](runner/sample.config.json)

| Setting | Purpose |
| --- | --- |
| `chats.suggestionsChat` | Receives submissions and moderation panels. Give the bot permission to post here. Anyone who can see a panel can use its controls, so restrict access to trusted reviewers. |
| `chats.targetChat` | Receives accepted posts. Give the bot permission to publish there. |
| `chats.cacheChat` | Receives intermediate copies, which can include forwarded originals. Give the bot access to a private cache chat. |
| `chats.language` | Language tag for the moderation panels. The default is `en`, and the bundled translations include `ru`. |

Start the bot from the repository root. Gradle runs the application from the `runner` directory, so the configuration path is relative to that directory.

```sh
./gradlew :plagubot.suggestionsbot.runner:run --args='local.config.json'
```

### Behavior settings

- Set `hello.m2` to customize the `/start` response. It uses Telegram MarkdownV2. A simple value is `Send a message to suggest a post`. To include a literal exclamation mark, write `\\!` in the JSON string. [Telegram MarkdownV2](https://core.telegram.org/bots/api#markdownv2-style)
- Include a `reviews` object when loading the review plugin. Set `acceptRequireApprove`, `rejectRequireApprove`, and `banRequireApprove` to control confirmation prompts. With an empty object, acceptance takes effect immediately. Rejecting a suggestion or banning its author opens a confirmation prompt.
- Set `publisher.beforeMessage` and `publisher.afterMessage` for messages around a publication attempt. Use `$user` and `$bot` as space-delimited placeholders in `publisher.template`, as in `Sent by $user via $bot`. Set `anonText` for anonymous attribution and `defaultUserText` for the link label when the submitter's profile is unavailable.

## Suggestion workflow

1. A user sends the bot a private message or uses `/start_suggestion` to open a draft.
2. The user can add more messages, select the attribution mode, then finish with the button or `/finish`. The draft can be discarded with `/cancel`.
3. The bot sends submitted content to the moderation chat. Reviewers can accept, reject, or ban the submitter. An acceptance triggers publication to the target chat.

The default runner keeps drafts in memory. PostgreSQL stores submitted suggestions, their message references, and status history.

## Build

```sh
./gradlew build
```

The Docker image uses the distribution archive produced by `distTar`.

```sh
./gradlew :plagubot.suggestionsbot.runner:distTar
docker build -t plagubot-suggestionsbot runner
```

Mount the runner configuration at `/config.json` in the container. Set the JDBC URL to an address reachable from the container. On the same Docker network as the example PostgreSQL service, use the service name `plaguposter_suggestions_postgres` and port 5432. [Dockerfile](runner/Dockerfile)

## Modules

| Module | Responsibility |
| --- | --- |
| `common` | Chat configuration, localization, and shared language and state services. |
| `suggestions` | Suggestion models, storage, and Telegram message resending. |
| `registrar` | Draft collection and the submitter's status panel. |
| `reviews` | Moderation panels, confirmations, and reviewer actions. |
| `publisher` | Delivery of accepted suggestions to the target chat. |
| `runner` | PlaguBot launcher, configuration example, and distribution. |

See the repository and plugin configuration details. [Suggestions module](suggestions/README.md)
