import java.io.*; import java.nio.file.*; import java.util.*; import java.util.regex.*; import java.util.zip.*;
/** Puts content/*.txt into index.html.  Run from the project folder:  java tools/Build.java  */
public class Build {
  static final Set<String> REMOVED = Set.of("life", "dsa", "hci");
  // ---- minimal JSON ----
  static String s; static int p;
  static void ws(){ while (p < s.length() && s.charAt(p) <= ' ') p++; }
  static Object val(){ ws(); char c = s.charAt(p);
    if (c == '{'){ var m = new LinkedHashMap<String,Object>(); p++; ws(); if (s.charAt(p) == '}'){ p++; return m; }
      while (true){ ws(); String k = str(); ws(); p++; m.put(k, val()); ws(); if (s.charAt(p++) == '}') return m; } }
    if (c == '['){ var l = new ArrayList<Object>(); p++; ws(); if (s.charAt(p) == ']'){ p++; return l; }
      while (true){ l.add(val()); ws(); if (s.charAt(p++) == ']') return l; } }
    if (c == '"') return str();
    int b = p; while (p < s.length() && ",]} \n\r\t".indexOf(s.charAt(p)) < 0) p++; String w = s.substring(b, p);
    return switch (w){ case "true" -> true; case "false" -> false; case "null" -> null; default -> new java.math.BigDecimal(w); }; }
  static String str(){ var o = new StringBuilder(); p++; while (true){ char c = s.charAt(p++); if (c == '"') return o.toString(); if (c != '\\'){ o.append(c); continue; }
      c = s.charAt(p++); switch (c){ case 'n' -> o.append('\n'); case 't' -> o.append('\t'); case 'r' -> o.append('\r'); case 'b' -> o.append('\b'); case 'f' -> o.append('\f');
        case 'u' -> { o.append((char) Integer.parseInt(s.substring(p, p + 4), 16)); p += 4; } default -> o.append(c); } } }
  static void out(Object v, StringBuilder o){
    if (v instanceof Map<?,?> m){ o.append('{'); boolean f = true; for (var e : m.entrySet()){ if (!f) o.append(','); f = false; out(e.getKey(), o); o.append(':'); out(e.getValue(), o); } o.append('}'); }
    else if (v instanceof List<?> l){ o.append('['); for (int i = 0; i < l.size(); i++){ if (i > 0) o.append(','); out(l.get(i), o); } o.append(']'); }
    else if (v instanceof String t){ o.append('"'); for (char c : t.toCharArray()){ if (c == '"' || c == '\\') o.append('\\').append(c); else if (c == '\n') o.append("\\n"); else if (c < 32) o.append(String.format("\\u%04x", (int) c)); else o.append(c); } o.append('"'); }
    else o.append(v); }
  // ---- content files ----
  static Map<String,Object> map(Object... kv){ var m = new LinkedHashMap<String,Object>(); for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i+1]); return m; }
  static Map<String,Object> bi(String ar, String en){ return map("ar", ar.replace("\\n", "\n"), "en", en.replace("\\n", "\n")); }
  static String[] cut(String l, int n, String at){ String[] a = l.split("¦", -1); for (int i = 0; i < a.length; i++) a[i] = a[i].strip(); if (a.length != n) throw new RuntimeException(at + ": expected " + n + " parts, found " + a.length + ": " + l); return a; }
  static List<Object> nums(String t){ var l = new ArrayList<Object>(); for (String x : t.split(",")) l.add(Integer.parseInt(x.strip())); return l; }
  @SuppressWarnings("unchecked") static Map<String,Object> chapter(Path f) throws IOException {
    var ch = new LinkedHashMap<String,Object>(); var sum = map("ar", "", "en", ""); var terms = new ArrayList<Object>(); var cards = new ArrayList<Object>(); var qs = new ArrayList<Map<String,Object>>();
    String id = "", sec = ""; var md = new StringBuilder(); Map<String,Object> q = null; String tf = null; int n = 0;
    for (String l : Files.readAllLines(f)){ n++; String at = f.getFileName() + ":" + n;
      if (l.startsWith("@")){ if (sec.equals("ar") || sec.equals("en")) sum.put(sec, md.toString().strip()); md.setLength(0);
        if (l.startsWith("@chapter ")){ String[] a = cut(l.substring(9), 4, at); id = a[0]; ch.put("id", id); ch.put("num", Integer.parseInt(id.replaceAll(".*ch", ""))); ch.put("source", a[1]); ch.put("title", bi(a[2], a[3])); sec = ""; }
        else sec = l.substring(1).strip(); continue; }
      if (sec.equals("ar") || sec.equals("en")){ md.append(l).append('\n'); continue; }
      if (l.isBlank()) continue;
      if (sec.equals("terms")){ String[] a = cut(l, 5, at); terms.add(map("id", id + ":t" + terms.size(), "kind", "term", "chapter", id, "term", bi(a[0], a[1]), "def", bi(a[2], a[3]), "slides", nums(a[4]))); }
      else if (sec.equals("cards")){ String[] a = cut(l, 5, at); cards.add(map("id", id + ":c" + cards.size(), "kind", "card", "chapter", id, "q", bi(a[0], a[1]), "a", bi(a[2], a[3]), "slides", nums(a[4]))); }
      else if (sec.equals("questions")){
        var h = Pattern.compile("(mcq|tf|fill|code|scenario) ([123]) \\[([\\d,]+)\\]( [TF])?").matcher(l);
        if (h.matches()){ q = map("id", id + ":q" + qs.size(), "kind", "q", "chapter", id, "type", h.group(1), "difficulty", Integer.parseInt(h.group(2)), "q", null, "options", new ArrayList<Object>(), "correct", -1, "explain", null, "why", new ArrayList<Object>(), "slides", nums(h.group(3))); qs.add(q); tf = h.group(4) == null ? null : h.group(4).strip();
          if (tf != null){ ((List<Object>) q.get("options")).addAll(List.of(bi("صح", "True"), bi("خطأ", "False"))); q.put("correct", tf.equals("T") ? 0 : 1); } continue; }
        var op = (List<Object>) q.get("options"); var why = (List<Object>) q.get("why"); String r = l.substring(2).strip();
        if (l.startsWith("Q:")){ String[] a = cut(r, 2, at); q.put("q", bi(a[0], a[1])); }
        else if (l.startsWith("E:")){ String[] a = cut(r, 2, at); q.put("explain", bi(a[0], a[1])); }
        else if (l.startsWith("W:")){ String[] a = cut(r, 2, at); why.add(tf.equals("T") ? null : bi(a[0], a[1])); why.add(tf.equals("T") ? bi(a[0], a[1]) : null); }
        else if (l.startsWith("+ ")){ String[] a = r.contains("¦") ? cut(r, 2, at) : new String[]{r, r}; if ((int) q.get("correct") != -1) throw new RuntimeException(at + ": two correct options"); q.put("correct", op.size()); op.add(bi(a[0], a[1])); why.add(null); }
        else if (l.startsWith("- ")){ String[] a = cut(r, 4, at); op.add(bi(a[0], a[1])); why.add(bi(a[2], a[3])); }
        else throw new RuntimeException(at + ": unknown line " + l); } }
    for (var x : qs){ int o = ((List<?>) x.get("options")).size(); if (o != (x.get("type").equals("tf") ? 2 : 4) || (int) x.get("correct") < 0 || x.get("q") == null || x.get("explain") == null || ((List<?>) x.get("why")).size() != o) throw new RuntimeException(f + ": incomplete question " + x.get("id")); }
    ch.put("summary", sum); ch.put("terms", terms); ch.put("cards", cards); ch.put("questions", qs);
    System.out.printf("  %s  terms %d  cards %d  questions %d%n", id, terms.size(), cards.size(), qs.size()); return ch; }
  @SuppressWarnings("unchecked") public static void main(String[] a) throws Exception {
    Path idx = Path.of("index.html"); String html = Files.readString(idx); var m = Pattern.compile("const DATA_B64 = \"([^\"]+)\"").matcher(html); if (!m.find()) throw new RuntimeException("DATA_B64 not found");
    s = new String(new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(m.group(1)))).readAllBytes(), "UTF-8"); p = 0; var d = (Map<String,Object>) val();
    var subs = (List<Object>) d.get("subjects"); var content = (Map<String,Object>) d.get("content"); var mine = new LinkedHashMap<String,Map<String,Object>>();
    for (String l : Files.readAllLines(Path.of("content/subjects.txt"))){ if (l.isBlank() || l.startsWith("#")) continue; String[] c = cut(l, 9, "subjects.txt");
      mine.put(c[0], map("id", c[0], "name", bi(c[1], c[2]), "code", c[3], "icon", c[4], "examDate", c[5], "period", Integer.parseInt(c[6]), "theme", c[7], "credit", c[8])); }
    subs.removeIf(x -> { var id = (String) ((Map<?,?>) x).get("id"); return REMOVED.contains(id) || mine.containsKey(id); }); REMOVED.forEach(content::remove);
    // only the first exam (net) shows its time; the rest show the date
    for (Object x : subs) if (!"net".equals(((Map<?,?>) x).get("id"))) ((Map<String,Object>) x).put("period", 0);
    for (var e : mine.entrySet()){ System.out.println(e.getKey()); var chs = new ArrayList<Object>(); List<Path> fs; try (var st = Files.list(Path.of("content"))){ fs = st.filter(x -> x.getFileName().toString().matches(e.getKey() + "-\\d+\\.txt")).sorted().toList(); }
      for (Path f : fs) chs.add(chapter(f)); subs.add(e.getValue()); content.put(e.getKey(), map("chapters", chs, "slides", new ArrayList<Object>())); }
    var o = new StringBuilder(); out(d, o); var bo = new ByteArrayOutputStream(); try (var gz = new GZIPOutputStream(bo){{ def.setLevel(9); }}){ gz.write(o.toString().getBytes("UTF-8")); }
    Files.writeString(idx, html.substring(0, m.start(1)) + Base64.getEncoder().encodeToString(bo.toByteArray()) + html.substring(m.end(1)));
    System.out.println("subjects: " + subs.stream().map(x -> (String) ((Map<?,?>) x).get("id")).toList() + "  index.html " + Files.size(idx) / 1024 + " KB"); }
}
