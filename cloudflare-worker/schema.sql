-- Cloudflare D1 schema for Dash board user state & widget preferences

CREATE TABLE IF NOT EXISTS users (
  google_sub TEXT PRIMARY KEY,
  email TEXT NOT NULL,
  display_name TEXT,
  avatar_url TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS user_preferences (
  google_sub TEXT PRIMARY KEY,
  city_name TEXT NOT NULL DEFAULT '東京',
  latitude REAL NOT NULL DEFAULT 35.6762,
  longitude REAL NOT NULL DEFAULT 139.6503,
  rss_feed_url TEXT NOT NULL DEFAULT 'https://feeds.bbci.co.uk/japanese/rss.xml',
  use_24h_clock INTEGER NOT NULL DEFAULT 1,
  blink_colon INTEGER NOT NULL DEFAULT 1,
  show_clock INTEGER NOT NULL DEFAULT 1,
  show_schedule INTEGER NOT NULL DEFAULT 1,
  show_news INTEGER NOT NULL DEFAULT 1,
  show_weather INTEGER NOT NULL DEFAULT 1,
  swap_columns INTEGER NOT NULL DEFAULT 0,
  swap_left_right_bottom INTEGER NOT NULL DEFAULT 0,
  alarm_month INTEGER NOT NULL DEFAULT 12,
  alarm_day INTEGER NOT NULL DEFAULT 30,
  alarm_hour INTEGER NOT NULL DEFAULT 21,
  alarm_minute INTEGER NOT NULL DEFAULT 30,
  alarm_enabled INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY (google_sub) REFERENCES users(google_sub) ON DELETE CASCADE
);
