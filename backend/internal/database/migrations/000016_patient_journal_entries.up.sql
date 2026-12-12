CREATE TABLE momken.patient_journal_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
    category TEXT NOT NULL CHECK (category IN ('mood','medical','lifestyle','personal')),
    title TEXT NOT NULL CHECK (length(btrim(title)) BETWEEN 1 AND 120),
    note TEXT NOT NULL DEFAULT '' CHECK (length(note) <= 2000),
    mood_score SMALLINT CHECK (mood_score BETWEEN 1 AND 5),
    energy_score SMALLINT CHECK (energy_score BETWEEN 1 AND 5),
    is_private BOOLEAN NOT NULL DEFAULT false,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((category = 'mood' AND mood_score IS NOT NULL AND energy_score IS NOT NULL) OR (category <> 'mood' AND mood_score IS NULL AND energy_score IS NULL))
);
CREATE INDEX patient_journal_entries_patient_time_idx ON momken.patient_journal_entries(patient_id, occurred_at DESC, created_at DESC);
