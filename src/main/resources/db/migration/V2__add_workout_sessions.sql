CREATE TABLE IF NOT EXISTS workout_sessions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    workout_uid TEXT NOT NULL UNIQUE,
    workout_date TEXT NOT NULL,
    start_time TEXT NOT NULL,
    end_time TEXT,
    sport_type TEXT NOT NULL,
    title TEXT NOT NULL,
    duration_seconds INTEGER NOT NULL,
    calories_kcal INTEGER NOT NULL,
    distance_meters INTEGER,
    avg_pace_sec_per_km INTEGER,
    avg_cadence_spm INTEGER,
    steps INTEGER,
    hr_min_bpm INTEGER,
    hr_avg_bpm INTEGER,
    hr_max_bpm INTEGER,
    cardio_load INTEGER,
    cardio_load_status TEXT,
    carbs_pct INTEGER,
    fat_pct INTEGER,
    protein_pct INTEGER,
    hr_zones_json TEXT NOT NULL,
    hr_timeline_json TEXT NOT NULL,
    laps_json TEXT NOT NULL,
    raw_header_base64 TEXT,
    updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_workout_sessions_workout_date ON workout_sessions(workout_date);
CREATE INDEX IF NOT EXISTS idx_workout_sessions_start_time ON workout_sessions(start_time DESC);
