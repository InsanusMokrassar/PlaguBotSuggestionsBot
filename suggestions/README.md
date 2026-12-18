# Suggestions module

The `suggestions` plugin registers the Exposed-backed suggestion repository and the shared Telegram message resender. The registrar writes new suggestions, the review plugin changes their status, and the publisher consumes acceptance events.

## Configure the plugin

Include `dev.inmo.plagubot.suggestionsbot.suggestions.Plugin` in the top-level `plugins` list alongside the other bot plugins. The sample provides the full list. [Runner configuration](../runner/sample.config.json)

The common plugin reads the chat settings from the top-level `chats` object. Use your own Telegram chat IDs.

```json
{
  "chats": {
    "suggestionsChat": -1001111111111,
    "targetChat": -1002222222222,
    "cacheChat": -1003333333333,
    "language": "en"
  }
}
```

| Setting | Purpose |
| --- | --- |
| `suggestionsChat` | Receives submissions and panels for trusted reviewers. |
| `targetChat` | Receives accepted posts. |
| `cacheChat` | Private chat used for intermediate Telegram messages during resending. |
| `language` | Language tag for the review panels. |

## Repository

`SuggestionsRepo` stores the author, the attribution preference, status history, and the chat and message IDs of each submission item. It also stores album identifiers and item positions so callers can reconstruct the submission. The review and publication plugins use the Telegram message references to retrieve content.

The plugin binds the same repository to `SuggestionsRepo`, `ReadSuggestionsRepo`, and `WriteSuggestionsRepo`. It configures `MessagesResender` with `chats.cacheChat`.

For the complete setup and launch commands, see the [project README](../README.md).
