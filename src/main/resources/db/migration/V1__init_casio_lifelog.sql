CREATE TABLE IF NOT EXISTS sync_dumps (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    dump_sha256 TEXT NOT NULL UNIQUE,
    report_date TEXT NOT NULL,
    captured_at TEXT NOT NULL,
    timezone_offset_minutes INTEGER NOT NULL,
    watch_model TEXT NOT NULL,
    raw_size_bytes INTEGER NOT NULL,
    raw_payload BLOB,
    received_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_sync_dumps_report_date ON sync_dumps(report_date);
CREATE INDEX IF NOT EXISTS idx_sync_dumps_received_at ON sync_dumps(received_at DESC);

CREATE TABLE IF NOT EXISTS daily_activity (
    report_date TEXT PRIMARY KEY,
    steps INTEGER NOT NULL,
    step_goal INTEGER NOT NULL,
    distance_meters INTEGER,
    calories_kcal INTEGER NOT NULL,
    active_calories_kcal INTEGER,
    hr_min_bpm INTEGER,
    hr_avg_bpm INTEGER,
    hr_max_bpm INTEGER,
    resting_hr_bpm INTEGER,
    cardio_load INTEGER,
    cardio_load_status TEXT,
    hourly_steps_json TEXT NOT NULL,
    activity_zones_json TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS heart_rate_samples (
    report_date TEXT NOT NULL,
    sample_time TEXT NOT NULL,
    bpm INTEGER NOT NULL,
    PRIMARY KEY (report_date, sample_time)
);

CREATE INDEX IF NOT EXISTS idx_heart_rate_samples_report_date ON heart_rate_samples(report_date);

CREATE TABLE IF NOT EXISTS sleep_sessions (
    report_date TEXT PRIMARY KEY,
    sleep_start TEXT NOT NULL,
    sleep_end TEXT NOT NULL,
    duration_minutes INTEGER NOT NULL,
    sleep_score INTEGER,
    deep_minutes INTEGER NOT NULL,
    light_minutes INTEGER NOT NULL,
    rem_minutes INTEGER NOT NULL,
    awake_minutes INTEGER NOT NULL,
    segments_json TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS nightly_recovery (
    report_date TEXT PRIMARY KEY,
    recharge_status TEXT,
    recharge_score INTEGER,
    ans_charge REAL,
    ans_status TEXT,
    sleep_charge INTEGER,
    hr_avg_sleep_bpm INTEGER,
    hrv_rmssd_ms INTEGER,
    breathing_rate_per_min REAL,
    updated_at TEXT NOT NULL
);
