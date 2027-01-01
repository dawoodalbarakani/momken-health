# ADR-006: Journal entries are private by default

- **Status:** Accepted
- **Date:** 2027-01-01
- **Decision owners:** Product approval recorded in the project conversation

## Context

The original journal schema defaulted is_private to false. The Go API also decoded an omitted JSON boolean as false. SQLStore.Create then wrote an activity timeline event containing the journal title whenever is_private was false. This made omission equivalent to consent to share a sensitive journal entry.

The existing schema does not record whether false was explicitly selected or merely supplied by the old default. Therefore historical false values cannot be treated as reliable evidence of user opt-in.

## Decision

1. Journal entries are private by default at the API and database layers.
2. An entry is shared only when the authenticated patient explicitly submits is_private: false.
3. Private entries never create activity timeline events. Shared entries may create a timeline event as currently implemented.
4. Migration 000020 changes the database default to true, changes legacy false entries to private, and deletes derived journal_entry activity events that contain journal titles.
5. The migration down script reverts only the schema default. It does not undo the privacy backfill or restore deleted timeline events, because doing so would re-expose data without evidence of explicit consent.
6. Any future Android journal UI/API client must default to private and require a deliberate user action to share.

## Consequences

- Existing entries whose previous false value may have been implicit become private.
- Existing derived journal activity events are removed.
- Explicitly shared entries created after this migration continue to be represented in the activity timeline.
- The activity timeline remains a summary feed, not a secondary store for private journal content.

## Verification

- API regression test: omitted is_private is stored as true.
- API regression test: explicit is_private: false remains shareable.
- Database integration test: patient_journal_entries.is_private defaults to true.
- Review migration behavior against a representative database before production rollout.
