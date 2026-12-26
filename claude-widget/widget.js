// One Quran verse a day: Arabic, Sahih International, and where the verse stands in its surah.
const VERSES = 6236, API = "https://api.alquran.cloud/v1/ayah/", EDITIONS = "/editions/quran-uthmani,en.sahih";

const M = Modifier, { Normal, SemiBold } = FontWeight;
// 1 calm sheet of clear glass: the verse stands plain on it, the only glass control is the round button, the only accent is the lane.
const P = ColorProvider, K = { ink: P("#0A1A38", "#FFFFFF"), soft: P("#34435F", "#CBD4E6"), tint: P("#1A5BD6", "#8DB4FF"), track: P(Color(0x260A1A38), Color(0x33FFFFFF)), rim: P(Color(0xB3FFFFFF), Color(0x40FFFFFF)), button: P(Color(0xD9FFFFFF), Color(0x2EFFFFFF)) };
const GROUND = Brush.meshGradient([P("#D3E0F5", "#18233C"), P("#D5D8F1", "#1D2040"), P("#CDE1EE", "#122A36"), P("#D9DCF0", "#191D38")]);

const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...(more?.maxLines > 1 && size < 20 ? { lineHeight: size * 1.3 } : {}), ...more });
const disc = (icon, says, onClick, size) => Box(M.size(size).clip(CircleShape).background(K.button, CircleShape).border(1, K.rim, CircleShape).clickable(onClick), { contentAlignment: Alignment.Center }, Icon(icon, M.size(20), { bold: true, tint: K.ink, contentDescription: says }));

const DAY = 86400000;
const dayAt = (year, month, day) => Date.UTC(year, month - 1, day) / DAY;
const FORMATS = new Map(), formatOf = (locale, options) => { const key = locale + JSON.stringify(options); if (!FORMATS.has(key)) FORMATS.set(key, new Intl.DateTimeFormat(locale, options)); return FORMATS.get(key); };
const dayOf = (when, zone) => {
  const p = {};
  for (const { type, value } of formatOf("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric" }).formatToParts(new Date(when))) p[type] = +value;
  return dayAt(p.year, p.month, p.day);
};
const partsOf = day => { const d = new Date(day * DAY); return { year: d.getUTCFullYear(), month: d.getUTCMonth() + 1, n: d.getUTCDate(), weekday: d.getUTCDay() }; };
const sayDay = (day, locale, options = { weekday: "short", month: "short", day: "numeric" }) => formatOf(locale, { ...options, timeZone: "UTC" }).format(new Date(day * DAY));
const dayOfYear = day => day - dayAt(partsOf(day).year, 1, 1) + 1;
const midnights = (now, n = 3) => Array.from({ length: n }, (_, i) => { const d = new Date(now); return { at: new Date(d.getFullYear(), d.getMonth(), d.getDate() + i + 1).getTime() + 1000, state: {} }; });
const dice = seed => () => (seed = (seed * 16807) % 2147483647) / 2147483647;

// The person's own shuffled order for the year: no verse comes twice in it.
const verseOf = (seed, day) => {
  const roll = dice((seed + partsOf(day).year * 7919) % 2147483646 + 1), all = Array.from({ length: VERSES }, (_, i) => i + 1);
  for (let i = VERSES - 1; i > 0; i--) { const j = Math.floor(roll() * (i + 1)); [all[i], all[j]] = [all[j], all[i]]; }
  return all[dayOfYear(day) - 1];
};
const getVerse = async n => {
  const r = await fetch(API + n + EDITIONS);
  if (!r.ok) throw new Error("status " + r.status);
  const [ar, en] = (await r.json()).data;
  return { n, ar: ar.text, en: en.text, surah: ar.surah.englishName, s: ar.surah.number, a: ar.numberInSurah, of: ar.surah.numberOfAyahs };
};
// What shows now: a verse that the person asked for today, else the verse of the day, else the last one that came, under its own date.
const shown = ctx => {
  const today = dayOf(ctx.now, ctx.timeZone), { extra, days } = ctx.state;
  return extra?.day === today ? extra : days.filter(d => d.day <= today).at(-1) ?? null;
};

// The width of a text in em, a little generous. Arabic marks take no width.
const em = text => [...text].reduce((w, c) => w + (/\p{M}/u.test(c) ? 0 : /[\u0600-\u06FF]/.test(c) ? 0.48 : /[ iljtfr.,;:'"!|()[\]-]/.test(c) ? 0.31 : /[mwMW]/.test(c) ? 0.88 : /[A-Z]/.test(c) ? 0.67 : 0.57), 0);
// The lines that a text takes at a size. A pause sign stays with the word before it.
const linesOf = (text, size, room) => {
  const words = text.split(" ").reduce((all, w) => { if (all.length && !em(w)) all[all.length - 1] += " " + w; else if (w) all.push(w); return all; }, []);
  const lines = [];
  let used = Infinity;
  for (const w of words) {
    const wide = em(w) * size;
    if (used + wide > room) { lines.push(w); used = wide; } else { lines[lines.length - 1] += " " + w; used += wide; }
  }
  return lines;
};
// A long verse as rows: at the pause signs in Arabic, at the sentences in English. Short parts share a row, only a part over `most` lines is split further.
const partsAt = (text, stop, size, room, most) => text.length <= 120 && !/[\u0600-\u06FF]/.test(text) ? [text] : text.split(stop)
  .reduce((all, p) => { if (all.length && (em(all.at(-1)) + em(p) + 0.3) * size <= 1.8 * room) all[all.length - 1] += " " + p; else all.push(p); return all; }, [])
  .flatMap(p => linesOf(p, size, room * most));

widget = {
  initialState: { seed: 0, days: [], extra: null },
  refreshMinutes: 360,
  // Today and the next 2 days come at once, so the verse changes at midnight without a connection.
  async load(ctx) {
    const s = ctx.state, today = dayOf(ctx.now, ctx.timeZone);
    if (!s.seed) s.seed = 1 + Math.floor(Math.random() * 1e9);
    const missing = [today, today + 1, today + 2].filter(day => !s.days.some(d => d.day === day));
    const got = await Promise.allSettled(missing.map(async day => ({ day, v: await getVerse(verseOf(s.seed, day)) })));
    s.days = [...s.days.filter(d => d.day >= today), ...got.filter(g => g.status === "fulfilled").map(g => g.value)].sort((a, b) => a.day - b.day);
    if (!s.days.some(d => d.day === today)) throw got.find(g => g.status === "rejected").reason;
  },
  timeline(ctx) { return midnights(ctx.now, 2); },
  actions: {
    async another(ctx) {
      const now = shown(ctx)?.v.n ?? 0;
      let n = 1 + Math.floor(Math.random() * VERSES);
      if (n === now) n = (n % VERSES) + 1;
      ctx.state.extra = { day: dayOf(ctx.now, ctx.timeZone), v: await getVerse(n) };
    },
    async today(ctx) { await widget.load(ctx); ctx.state.extra = null; },
  },
  leftOut: { small: ["today"] },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.size, E = edge(ctx), scale = ctx.fontScale, now = shown(ctx), v = now?.v;
    const small = f === "small", high = f === "tall" || f === "large", low = !high && W >= 200 && H < 150 + 40 * scale, flat = low && H < 130, big = f === "large" && H >= 480 ? 1.5 : 1;
    const middle = { verticalAlignment: Alignment.CenterVertically }, inner = W - 2 * E, narrow = inner / scale < 135, tight = H < 190 ? 4 : 8;

    // The lane: how far into its surah the verse stands.
    const bar = 6 * big, share = v ? v.a / v.of : 0;
    const lane = m => Row(m.height(bar).clip(CircleShape).background(K.track).semantics({ contentDescription: v ? "Verse " + v.a + " of " + v.of + " in " + v.surah : "No verse yet" }),
      Box(M.weight(Math.max(0.001, share)).fillMaxHeight().background(K.tint, CircleShape)), Spacer(M.weight(Math.max(0.001, 1 - share))));

    // The head: surah and number, the date, and the way back to today's verse. A narrow tall cell takes 2 lines for it.
    const back = small ? null : IconButton(M.size(20).requiredSize(32), { onClick: action("today") }, Icon("arrowClockwise", M.size(20), { tint: K.ink, contentDescription: "Today's verse" }));
    const spaced = { ...middle, horizontalArrangement: Arrangement.spacedBy(8) }, stacked = high && inner / scale < 260;
    const date = now && !small ? sayDay(now.day, ctx.locale, stacked && narrow ? { month: "short", day: "numeric" } : undefined) : null;
    const dateToo = date && !stacked && inner - (low ? 52 : 0) >= 280 * scale;
    const titleRoom = inner - (low ? 52 : 0) - (small || stacked ? 0 : 28) - (dateToo ? 8 + em(date) * 15 * scale : 0);
    const named = v && v.surah + " " + v.s + ":" + v.a, title = !v ? "Quran" : em(named) * 15 * scale <= titleRoom ? named : "Quran " + v.s + ":" + v.a;
    const name = say(title, 15, SemiBold, K.ink, M.weight(1)), D = small || low ? 40 : 44, line = M.fillMaxWidth().heightIn({ min: 20 * scale });
    const head = stacked ? [Row(line, spaced, name), Spacer(M.height(4)), Row(line, spaced, say(date ?? "", 15, Normal, K.soft, M.weight(1)), back)]
      : Row(line, spaced, name, dateToo ? say(date, 15, Normal, K.soft) : null, back);

    // The words: whole where they fit, the largest size first. Else they scroll, by the line, so that no line is cut.
    const headHigh = 20 * scale * (stacked ? 2 : 1) + (stacked ? 4 : 0), footHigh = low ? (flat ? 0 : tight + bar) : tight + D + (narrow && high ? 24 * scale : 0);
    const left = H - 2 * (low ? 12 : E) - headHigh - tight - footHigh, room = inner - (low ? 52 : 0);
    const words = () => {
      for (const [a, e] of [...(big > 1 ? [[48, 24], [40, 22]] : []), [34, 20], [28, 17], [20, 15]]) {
        const A = a * scale, B = e * scale, longest = Math.max(...v.ar.split(" ").map(em)) * A;
        if (longest <= room && linesOf(v.ar, A, room).length * 1.8 * A + 8 + linesOf(v.en, B, room).length * 1.3 * B <= left)
          return Column(M.weight(1).fillMaxWidth(), { verticalArrangement: Arrangement.Center }, arabic(v.ar, a), say(v.en, e, Normal, K.soft, M.fillMaxWidth().padding({ top: 8 }), { maxLines: 40 }));
      }
      // Rows of half the room at most (a third in a high cell), so several show. Those in view share the slack: the list ends on a whole row.
      const e = room < 130 ? 13 : 15, A = 20 * scale, B = e * scale, most = (line, gap) => Math.max(1, Math.floor((left / (high ? 3 : 2) - gap) / line));
      const cut = more => [...partsAt(v.ar, /(?<=[\u06D6-\u06DB])\s+/, A, room, more * most(1.8 * A, 0)).map(t => ({ t, ar: true, n: linesOf(t, A, room).length })).map(p => ({ ...p, h: p.n * 1.8 * A + (p.n > 1 ? 10 : 0) })),
        ...partsAt(v.en, /(?<=[.;?!]["']?)\s+/, B, room, more * most(1.3 * B, 12)).map(t => ({ t, h: linesOf(t, B, room).length * 1.3 * B + 12 }))];
      let sum = 0, seen = 0, parts = cut(1);
      for (let more = 2; parts.length > 80; more++) parts = cut(more);   // a list holds 100 rows, and 2:282 has more lines than that in a small cell
      while (seen < parts.length && sum + parts[seen].h <= left) sum += parts[seen++].h;
      return LazyColumn(M.weight(1), itemsIndexed(parts, { key: i => v.n + "-" + i }, (i, p) => Box(M.fillMaxWidth().heightIn({ min: i < seen ? (p.h * left) / sum : p.h }), { contentAlignment: Alignment.CenterStart },
        p.ar ? arabic(p.t, 20) : say(p.t, e, Normal, K.soft, M.fillMaxWidth(), { maxLines: 60 }))));
    };
    // The invisible marks keep a pause sign at the end of a line on its own side.
    const arabic = (text, size) => CompositionLocalProvider(LocalLayoutDirection.provides(LayoutDirection.Rtl), Text("\u200F" + text.replace(/[\u06D6-\u06DB]/g, "$&\u200F") + "\u200F", M.fillMaxWidth(), { fontSize: size, color: K.ink, letterSpacing: 0, textAlign: TextAlign.Start }));
    const body = v ? words() : Column(M.weight(1).fillMaxWidth(), { verticalArrangement: Arrangement.Center }, say("Your first verse is on its way", room < 200 ? 15 : 20, SemiBold, K.ink, M, { maxLines: 4 }));
    const round = disc("shuffle", "Another verse", action("another"), D), root = child => Surface({ color: GROUND, contentColor: K.ink }, Box(M.fillMaxSize(), Box(M.matchParentSize().border(1.5, K.rim, WidgetCornerShape)), child));
    if (low) return root(Row(M.fillMaxSize().padding({ horizontal: E, vertical: 12 }), { ...middle, horizontalArrangement: Arrangement.spacedBy(12) },
      Column(M.weight(1).fillMaxHeight(), head, Spacer(M.height(tight)), body, flat ? null : [Spacer(M.height(tight)), lane(M.fillMaxWidth())]), round));
    const caption = v && high ? say(title === named ? v.a + " of " + v.of : v.surah, 13, Normal, K.soft) : null;
    const foot = Row(M.fillMaxWidth(), { ...middle, horizontalArrangement: Arrangement.spacedBy(narrow ? 12 : 20) }, Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(8) }, lane(M.fillMaxWidth()), narrow ? null : caption), round);
    return root(Column(M.fillMaxSize().padding(E), head, Spacer(M.height(tight)), body, Spacer(M.height(tight)), narrow && caption ? Box(M.height(24 * scale), caption) : null, foot));
  },
};
