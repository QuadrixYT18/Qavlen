# Migration Guides

This page collects migration notes for changes that affect existing Qavlen projects. Keep the existing `de.quadrixyt.qavlen` package names when updating library modules.

## Removed `qavlen-adventure`

The `qavlen-adventure` artifact was removed in 0.4.1. Use `qavlen-language` for `AdventureMessages`, or `qavlen-config` for `MessageComponents` and `PlaceholderFormatter`. See [Adventure and MiniMessage](Adventure#migrating-from-qavlen-adventure).

## Database migration behavior

`storage` supports SQLite, MariaDB and PostgreSQL. Cross-database migration is deliberately restricted and rejects schemas with unsupported indexes, foreign keys, or auto-increment behavior before writing. See [Storage](Storage#switching-databases).
