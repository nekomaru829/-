export interface Env {
  DASHBOARD_KV?: KVNamespace;
  DASHBOARD_DB?: D1Database;
  DEFAULT_RSS_FEED?: string;
  SESSION_SECRET?: string;
  GOOGLE_WEB_CLIENT_ID?: string;
}

interface GoogleTokenInfo {
  sub: string;
  email: string;
  name?: string;
  picture?: string;
  aud?: string;
  exp?: string;
}

interface TimetableItem {
  id: string;
  period: number;
  subject: string;
  detail: string;
  startTime: string;
  endTime: string;
}

interface ScheduleItem {
  id: string;
  title: string;
  startTime: string;
  endTime: string;
  startMinutes: number;
  endMinutes: number;
  description: string;
  location: string;
  hasNotes: boolean;
  hasLocation: boolean;
}

interface TaskItem {
  id: string;
  title: string;
  dueLabel: string;
  notes: string;
  completed: boolean;
}

const TIMETABLE_REGEX = /^([0-9０-９]+)\s*時間目[\s　]+(.+)$/;

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PUT, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Google-Access-Token",
};

function jsonResponse(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
    },
  });
}

function normalizeFullWidthDigits(input: string): string {
  return input.replace(/[０-９]/g, (ch) =>
    String.fromCharCode(ch.charCodeAt(0) - 0xfee0)
  );
}

export function parseTimetableTitle(summary: string): { period: number; subject: string } | null {
  const match = summary.trim().match(TIMETABLE_REGEX);
  if (!match) return null;
  const period = parseInt(normalizeFullWidthDigits(match[1]), 10);
  if (Number.isNaN(period) || period <= 0) return null;
  return { period, subject: match[2].trim() };
}

function formatTimeHHMM(isoString?: string): { hhmm: string; minutes: number } {
  if (!isoString) return { hhmm: "00:00", minutes: 0 };
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return { hhmm: "00:00", minutes: 0 };
  const jst = new Date(date.getTime() + 9 * 60 * 60 * 1000);
  const h = jst.getUTCHours();
  const m = jst.getUTCMinutes();
  return {
    hhmm: `${String(h).padStart(2, "0")}:${String(m).padStart(2, "0")}`,
    minutes: h * 60 + m,
  };
}

function decodeXmlEntities(str: string): string {
  return str
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/<[^>]+>/g, "")
    .trim();
}

function extractTag(block: string, tag: string): string {
  const re = new RegExp(`<${tag}[^>]*>([\\s\\S]*?)<\\/${tag}>`, "i");
  const m = block.match(re);
  return m ? decodeXmlEntities(m[1]) : "";
}

function extractThumbnail(block: string): string {
  const mediaThumb = block.match(/<media:thumbnail[^>]+url=["']([^"']+)["']/i);
  if (mediaThumb) return mediaThumb[1];
  const mediaContent = block.match(/<media:content[^>]+url=["']([^"']+)["']/i);
  if (mediaContent) return mediaContent[1];
  const enclosure = block.match(/<enclosure[^>]+url=["']([^"']+)["']/i);
  if (enclosure) return enclosure[1];
  const imgSrc = block.match(/<img[^>]+src=["']([^"']+)["']/i);
  if (imgSrc) return imgSrc[1];
  return "";
}

async function signSessionToken(payload: object, secret: string): Promise<string> {
  const encoder = new TextEncoder();
  const data = btoa(JSON.stringify(payload));
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBuffer = await crypto.subtle.sign("HMAC", key, encoder.encode(data));
  const sig = btoa(String.fromCharCode(...new Uint8Array(sigBuffer)));
  return `${data}.${sig}`;
}

async function verifySessionToken(token: string, secret: string): Promise<{ sub: string } | null> {
  const parts = token.split(".");
  if (parts.length !== 2) return null;
  const [data, sig] = parts;
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const sigBytes = Uint8Array.from(atob(sig), (c) => c.charCodeAt(0));
  const valid = await crypto.subtle.verify("HMAC", key, sigBytes, encoder.encode(data));
  if (!valid) return null;
  const parsed = JSON.parse(atob(data)) as { sub: string; exp: number };
  if (parsed.exp < Date.now()) return null;
  return { sub: parsed.sub };
}

async function handleWeather(url: URL, env: Env): Promise<Response> {
  const lat = url.searchParams.get("lat") ?? "35.6762";
  const lon = url.searchParams.get("lon") ?? "139.6503";
  const city = url.searchParams.get("city") ?? "東京";
  const cacheKey = `weather:${lat}:${lon}`;

  const cached = await env.DASHBOARD_KV?.get(cacheKey);
  if (cached) {
    return jsonResponse(JSON.parse(cached));
  }

  const meteoUrl =
    `https://api.open-meteo.com/v1/forecast?latitude=${encodeURIComponent(lat)}` +
    `&longitude=${encodeURIComponent(lon)}` +
    `&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m` +
    `&hourly=temperature_2m,precipitation_probability,weather_code,visibility` +
    `&daily=temperature_2m_max,temperature_2m_min` +
    `&timezone=Asia%2FTokyo&forecast_days=2`;

  const res = await fetch(meteoUrl);
  if (!res.ok) {
    return jsonResponse({ error: "Upstream weather fetch failed" }, 502);
  }
  const data = await res.json<Record<string, unknown>>();
  const payload = { city, latitude: Number(lat), longitude: Number(lon), openMeteo: data };

  await env.DASHBOARD_KV?.put(cacheKey, JSON.stringify(payload), { expirationTtl: 600 });
  return jsonResponse(payload);
}

async function handleNews(url: URL, env: Env): Promise<Response> {
  const feedUrl =
    url.searchParams.get("feed") ??
    env.DEFAULT_RSS_FEED ??
    "https://feeds.bbci.co.uk/japanese/rss.xml";
  const cacheKey = `news:${feedUrl}`;

  const cached = await env.DASHBOARD_KV?.get(cacheKey);
  if (cached) {
    return jsonResponse(JSON.parse(cached));
  }

  const res = await fetch(feedUrl, {
    headers: { "User-Agent": "DashBoardWorker/1.0" },
  });
  if (!res.ok) {
    return jsonResponse({ error: "RSS feed fetch failed" }, 502);
  }
  const xml = await res.text();
  const channelTitle = extractTag(xml.split(/<item/i)[0] ?? xml, "title") || "ニュース";
  const itemMatches = xml.match(/<item[\s\S]*?<\/item>/gi) ?? [];

  const articles = itemMatches.slice(0, 12).map((item, idx) => ({
    id: String(idx),
    title: extractTag(item, "title"),
    summary: extractTag(item, "description"),
    link: extractTag(item, "link"),
    pubDate: extractTag(item, "pubDate"),
    thumbnailUrl: extractThumbnail(item),
    source: channelTitle,
  }));

  const payload = { feedUrl, sourceTitle: channelTitle, articles };
  await env.DASHBOARD_KV?.put(cacheKey, JSON.stringify(payload), { expirationTtl: 600 });
  return jsonResponse(payload);
}

async function handleGoogleAuth(request: Request, env: Env): Promise<Response> {
  const body = await request.json<{ idToken?: string }>();
  if (!body.idToken) {
    return jsonResponse({ error: "Missing idToken" }, 400);
  }

  const verifyRes = await fetch(
    `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(body.idToken)}`
  );
  if (!verifyRes.ok) {
    return jsonResponse({ error: "Invalid Google ID token" }, 401);
  }

  const info = await verifyRes.json<GoogleTokenInfo>();
  if (env.GOOGLE_WEB_CLIENT_ID && info.aud !== env.GOOGLE_WEB_CLIENT_ID) {
    return jsonResponse({ error: "Token audience mismatch" }, 401);
  }

  const now = Date.now();
  await env.DASHBOARD_DB?.prepare(
    `INSERT INTO users (google_sub, email, display_name, avatar_url, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?)
     ON CONFLICT(google_sub) DO UPDATE SET
       email = excluded.email,
       display_name = excluded.display_name,
       avatar_url = excluded.avatar_url,
       updated_at = excluded.updated_at`
  )
    .bind(info.sub, info.email, info.name ?? "", info.picture ?? "", now, now)
    .run();

  const secret = env.SESSION_SECRET ?? "dev-dashboard-secret-change-in-prod";
  const sessionToken = await signSessionToken(
    { sub: info.sub, exp: now + 7 * 24 * 60 * 60 * 1000 },
    secret
  );

  return jsonResponse({
    sessionToken,
    user: {
      sub: info.sub,
      email: info.email,
      name: info.name ?? "",
      picture: info.picture ?? "",
    },
  });
}

async function handleCalendarSync(request: Request, url: URL): Promise<Response> {
  const googleToken = request.headers.get("X-Google-Access-Token");
  if (!googleToken) {
    return jsonResponse({ error: "Missing X-Google-Access-Token header" }, 401);
  }

  const calendarId = url.searchParams.get("calendarId") ?? "primary";
  const timeMin = url.searchParams.get("timeMin") ?? new Date(Date.now() - 6 * 3600_000).toISOString();
  const timeMax = url.searchParams.get("timeMax") ?? new Date(Date.now() + 24 * 3600_000).toISOString();

  const [eventsRes, tasksRes] = await Promise.all([
    fetch(
      `https://www.googleapis.com/calendar/v3/calendars/${encodeURIComponent(calendarId)}/events` +
        `?singleEvents=true&orderBy=startTime&timeMin=${encodeURIComponent(timeMin)}&timeMax=${encodeURIComponent(timeMax)}`,
      { headers: { Authorization: `Bearer ${googleToken}` } }
    ),
    fetch(
      "https://tasks.googleapis.com/tasks/v1/lists/@default/tasks?showCompleted=true&maxResults=25",
      { headers: { Authorization: `Bearer ${googleToken}` } }
    ),
  ]);

  if (!eventsRes.ok) {
    return jsonResponse({ error: "Google Calendar API failed", status: eventsRes.status }, eventsRes.status);
  }

  const eventsJson = await eventsRes.json<{
    items?: Array<{
      id: string;
      summary?: string;
      description?: string;
      location?: string;
      start?: { dateTime?: string; date?: string };
      end?: { dateTime?: string; date?: string };
    }>;
  }>();

  const timetable: TimetableItem[] = [];
  const schedule: ScheduleItem[] = [];

  for (const ev of eventsJson.items ?? []) {
    const title = ev.summary ?? "(無題)";
    const start = formatTimeHHMM(ev.start?.dateTime ?? ev.start?.date);
    const end = formatTimeHHMM(ev.end?.dateTime ?? ev.end?.date);
    const parsedPeriod = parseTimetableTitle(title);

    if (parsedPeriod) {
      // Strictly route "〇時間目 〇〇" events ONLY to timetable with exact event description
      timetable.push({
        id: ev.id,
        period: parsedPeriod.period,
        subject: parsedPeriod.subject,
        detail: (ev.description ?? "").trim(),
        startTime: start.hhmm,
        endTime: end.hhmm,
      });
    } else {
      schedule.push({
        id: ev.id,
        title,
        startTime: start.hhmm,
        endTime: end.hhmm,
        startMinutes: start.minutes,
        endMinutes: Math.max(end.minutes, start.minutes + 15),
        description: (ev.description ?? "").trim(),
        location: (ev.location ?? "").trim(),
        hasNotes: Boolean(ev.description?.trim()),
        hasLocation: Boolean(ev.location?.trim()),
      });
    }
  }

  timetable.sort((a, b) => a.period - b.period);

  const tasks: TaskItem[] = [];
  if (tasksRes.ok) {
    const tasksJson = await tasksRes.json<{
      items?: Array<{
        id: string;
        title?: string;
        notes?: string;
        due?: string;
        status?: string;
      }>;
    }>();
    for (const t of tasksJson.items ?? []) {
      if (!t.title) continue;
      tasks.push({
        id: t.id,
        title: t.title,
        dueLabel: t.due ? t.due.slice(0, 10) : "今日",
        notes: (t.notes ?? "").trim(),
        completed: t.status === "completed",
      });
    }
  }

  return jsonResponse({ timetable, schedule, tasks });
}

async function handlePreferences(request: Request, env: Env): Promise<Response> {
  const authHeader = request.headers.get("Authorization") ?? "";
  const token = authHeader.replace(/^Bearer\s+/i, "");
  const secret = env.SESSION_SECRET ?? "dev-dashboard-secret-change-in-prod";
  const verified = token ? await verifySessionToken(token, secret) : null;
  if (!verified) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }
  if (!env.DASHBOARD_DB) {
    return jsonResponse({ error: "D1 database not bound" }, 503);
  }

  if (request.method === "GET") {
    const row = await env.DASHBOARD_DB.prepare(
      "SELECT * FROM user_preferences WHERE google_sub = ?"
    )
      .bind(verified.sub)
      .first();
    return jsonResponse({ preferences: row ?? null });
  }

  if (request.method === "PUT") {
    const body = await request.json<Record<string, unknown>>();
    const now = Date.now();
    await env.DASHBOARD_DB.prepare(
      `INSERT INTO user_preferences (
        google_sub, city_name, latitude, longitude, rss_feed_url,
        use_24h_clock, blink_colon, show_clock, show_schedule, show_news, show_weather,
        swap_columns, swap_left_right_bottom, alarm_month, alarm_day, alarm_hour, alarm_minute, alarm_enabled, updated_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(google_sub) DO UPDATE SET
        city_name = excluded.city_name,
        latitude = excluded.latitude,
        longitude = excluded.longitude,
        rss_feed_url = excluded.rss_feed_url,
        use_24h_clock = excluded.use_24h_clock,
        blink_colon = excluded.blink_colon,
        show_clock = excluded.show_clock,
        show_schedule = excluded.show_schedule,
        show_news = excluded.show_news,
        show_weather = excluded.show_weather,
        swap_columns = excluded.swap_columns,
        swap_left_right_bottom = excluded.swap_left_right_bottom,
        alarm_month = excluded.alarm_month,
        alarm_day = excluded.alarm_day,
        alarm_hour = excluded.alarm_hour,
        alarm_minute = excluded.alarm_minute,
        alarm_enabled = excluded.alarm_enabled,
        updated_at = excluded.updated_at`
    )
      .bind(
        verified.sub,
        String(body.cityName ?? "東京"),
        Number(body.latitude ?? 35.6762),
        Number(body.longitude ?? 139.6503),
        String(body.rssFeedUrl ?? "https://feeds.bbci.co.uk/japanese/rss.xml"),
        body.use24hClock === false ? 0 : 1,
        body.blinkColon === false ? 0 : 1,
        body.showClock === false ? 0 : 1,
        body.showSchedule === false ? 0 : 1,
        body.showNews === false ? 0 : 1,
        body.showWeather === false ? 0 : 1,
        body.swapColumns ? 1 : 0,
        body.swapLeftRightBottom ? 1 : 0,
        Number(body.alarmMonth ?? 12),
        Number(body.alarmDay ?? 30),
        Number(body.alarmHour ?? 21),
        Number(body.alarmMinute ?? 30),
        body.alarmEnabled ? 1 : 0,
        now
      )
      .run();

    return jsonResponse({ ok: true, updatedAt: now });
  }

  return jsonResponse({ error: "Method not allowed" }, 405);
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    try {
      if (url.pathname === "/health") {
        return jsonResponse({ status: "ok", service: "dash-board-worker" });
      }
      if (url.pathname === "/api/weather" && request.method === "GET") {
        return await handleWeather(url, env);
      }
      if (url.pathname === "/api/news" && request.method === "GET") {
        return await handleNews(url, env);
      }
      if (url.pathname === "/api/auth/google" && request.method === "POST") {
        return await handleGoogleAuth(request, env);
      }
      if (url.pathname === "/api/calendar/sync" && request.method === "GET") {
        return await handleCalendarSync(request, url);
      }
      if (url.pathname === "/api/preferences") {
        return await handlePreferences(request, env);
      }
      return jsonResponse({ error: "Not found" }, 404);
    } catch (err) {
      return jsonResponse(
        { error: err instanceof Error ? err.message : "Internal server error" },
        500
      );
    }
  },
};
