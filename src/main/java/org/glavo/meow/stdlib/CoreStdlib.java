// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.stdlib;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.glavo.meow.MeowContext;
import org.glavo.meow.value.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.glavo.meow.stdlib.MeowStdlibRegistry.registerFn;
import static org.glavo.meow.stdlib.MeowStdlibRegistry.registerValue;

public final class CoreStdlib {
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static void registerAll() {
        // Constants
        registerValue("true", 0x100001, MeowBoolValue.TRUE);
        registerValue("false", 0x100002, MeowBoolValue.FALSE);
        registerValue("unit", 0x100003, MeowUnit.UNIT);

        // Logic & Comparison
        registerFn("not", 0x100004, (ctx, args) -> MeowBoolValue.of(!MeowBoolValue.isTruthy(arg(args, 0))));
        registerFn("=", 0x100005, (ctx, args) -> MeowBoolValue.of(valuesEqual(ctx, arg(args, 0), arg(args, 1))));
        registerFn("!=", 0x100006, (ctx, args) -> MeowBoolValue.of(!valuesEqual(ctx, arg(args, 0), arg(args, 1))));
        registerFn("<", 0x100007, (ctx, args) -> MeowBoolValue.of(compareValues(ctx, arg(args, 0), arg(args, 1)) < 0));
        registerFn("<=", 0x100008, (ctx, args) -> MeowBoolValue.of(compareValues(ctx, arg(args, 0), arg(args, 1)) <= 0));
        registerFn(">", 0x100009, (ctx, args) -> MeowBoolValue.of(compareValues(ctx, arg(args, 0), arg(args, 1)) > 0));
        registerFn(">=", 0x10000A, (ctx, args) -> MeowBoolValue.of(compareValues(ctx, arg(args, 0), arg(args, 1)) >= 0));

        // Arithmetic
        registerFn("+", 0x100010, (ctx, args) -> {
            long sum = 0;
            for (MeowValue v : args) sum += toLong(ctx, v);
            return new MeowIntegerValue(sum);
        });
        registerFn("-", 0x100011, (ctx, args) -> {
            if (args.size() == 1) return new MeowIntegerValue(-toLong(ctx, args.get(0)));
            long res = toLong(ctx, arg(args, 0));
            for (int i = 1; i < args.size(); i++) res -= toLong(ctx, args.get(i));
            return new MeowIntegerValue(res);
        });
        registerFn("*", 0x100012, (ctx, args) -> {
            long prod = 1;
            for (MeowValue v : args) prod *= toLong(ctx, v);
            return new MeowIntegerValue(prod);
        });
        registerFn("/", 0x100013, (ctx, args) -> new MeowIntegerValue(toLong(ctx, arg(args, 0)) / toLong(ctx, arg(args, 1))));
        registerFn("%", 0x100014, (ctx, args) -> new MeowIntegerValue(toLong(ctx, arg(args, 0)) % toLong(ctx, arg(args, 1))));
        registerFn("min", 0x100015, (ctx, args) -> new MeowIntegerValue(Math.min(toLong(ctx, arg(args, 0)), toLong(ctx, arg(args, 1)))));
        registerFn("max", 0x100016, (ctx, args) -> new MeowIntegerValue(Math.max(toLong(ctx, arg(args, 0)), toLong(ctx, arg(args, 1)))));
        registerFn("abs", 0x100017, (ctx, args) -> new MeowIntegerValue(Math.abs(toLong(ctx, arg(args, 0)))));

        // Conversion & Type Checks
        registerFn("int", 0x100020, (ctx, args) -> new MeowIntegerValue(toLong(ctx, arg(args, 0))));
        registerFn("str", 0x100021, (ctx, args) -> {
            StringBuilder sb = new StringBuilder();
            for (MeowValue v : args) sb.append(v.toDisplayString(ctx));
            return MeowText.of(sb.toString());
        });
        registerFn("type-of", 0x100022, (ctx, args) -> {
            MeowValue v = arg(args, 0);
            if (v == MeowUnit.UNIT) return MeowText.of("unit");
            if (v instanceof MeowIntegerValue) return MeowText.of("int");
            if (v instanceof MeowBoolValue) return MeowText.of("bool");
            if (v instanceof MeowText) return MeowText.of("text");
            if (v instanceof MeowList) return MeowText.of("list");
            if (v instanceof MeowMap) return MeowText.of("map");
            if (v instanceof MeowObject obj) return MeowText.of(obj.kind());
            return MeowText.of("function");
        });
        registerFn("is-unit?", 0x100023, (ctx, args) -> MeowBoolValue.of(arg(args, 0) == MeowUnit.UNIT));
        registerFn("is-list?", 0x100024, (ctx, args) -> MeowBoolValue.of(arg(args, 0) instanceof MeowList));
        registerFn("is-map?", 0x100025, (ctx, args) -> MeowBoolValue.of(arg(args, 0) instanceof MeowMap));
        registerFn("is-int?", 0x100026, (ctx, args) -> MeowBoolValue.of(arg(args, 0) instanceof MeowIntegerValue));
        registerFn("is-text?", 0x100027, (ctx, args) -> MeowBoolValue.of(arg(args, 0) instanceof MeowText));
        registerFn("is-bool?", 0x100028, (ctx, args) -> MeowBoolValue.of(arg(args, 0) instanceof MeowBoolValue));

        // Runtime
        registerFn("throw", 0x100030, (ctx, args) -> {
            throw new RuntimeException(args.isEmpty() ? "MeowError" : toStr(ctx, args.get(0)));
        });
        registerFn("import", 0x100031, (ctx, args) -> {
            String rel = toStr(ctx, arg(args, 0));
            try {
                ctx.importFile(rel);
                return MeowBoolValue.TRUE;
            } catch (IOException e) {
                throw new RuntimeException("Failed to import " + rel + ": " + e.getMessage(), e);
            }
        });
        registerFn("args", 0x100032, (ctx, args) -> {
            List<MeowValue> list = new ArrayList<>();
            for (String s : ctx.getCliArgs()) list.add(MeowText.of(s));
            return new MeowList(list);
        });
        registerFn("sleep", 0x100033, (ctx, args) -> {
            try {
                Thread.sleep(toLong(ctx, arg(args, 0)));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return MeowUnit.UNIT;
        });
        registerFn("now-ms", 0x100034, (ctx, args) -> new MeowIntegerValue(System.currentTimeMillis()));

        // Strings
        registerFn("str-concat", 0x200001, (ctx, args) -> {
            StringBuilder sb = new StringBuilder();
            for (MeowValue v : args) sb.append(v.toDisplayString(ctx));
            return MeowText.of(sb.toString());
        });
        registerFn("str-len", 0x200002, (ctx, args) -> new MeowIntegerValue(toStr(ctx, arg(args, 0)).length()));
        registerFn("str-sub", 0x200003, (ctx, args) -> {
            String s = toStr(ctx, arg(args, 0));
            int start = Math.max(0, Math.min(s.length(), (int) toLong(ctx, arg(args, 1))));
            if (args.size() >= 3) {
                int end = Math.max(start, Math.min(s.length(), (int) toLong(ctx, args.get(2))));
                return MeowText.of(s.substring(start, end));
            }
            return MeowText.of(s.substring(start));
        });
        registerFn("str-index-of", 0x200004, (ctx, args) -> new MeowIntegerValue(toStr(ctx, arg(args, 0)).indexOf(toStr(ctx, arg(args, 1)))));
        registerFn("str-last-index-of", 0x200005, (ctx, args) -> new MeowIntegerValue(toStr(ctx, arg(args, 0)).lastIndexOf(toStr(ctx, arg(args, 1)))));
        registerFn("str-contains?", 0x200006, (ctx, args) -> MeowBoolValue.of(toStr(ctx, arg(args, 0)).contains(toStr(ctx, arg(args, 1)))));
        registerFn("str-starts-with?", 0x200007, (ctx, args) -> MeowBoolValue.of(toStr(ctx, arg(args, 0)).startsWith(toStr(ctx, arg(args, 1)))));
        registerFn("str-ends-with?", 0x200008, (ctx, args) -> MeowBoolValue.of(toStr(ctx, arg(args, 0)).endsWith(toStr(ctx, arg(args, 1)))));
        registerFn("str-trim", 0x200009, (ctx, args) -> MeowText.of(toStr(ctx, arg(args, 0)).trim()));
        registerFn("str-lower", 0x20000A, (ctx, args) -> MeowText.of(toStr(ctx, arg(args, 0)).toLowerCase(Locale.ROOT)));
        registerFn("str-upper", 0x20000B, (ctx, args) -> MeowText.of(toStr(ctx, arg(args, 0)).toUpperCase(Locale.ROOT)));
        registerFn("str-replace", 0x20000C, (ctx, args) -> MeowText.of(toStr(ctx, arg(args, 0)).replace(toStr(ctx, arg(args, 1)), toStr(ctx, arg(args, 2)))));
        registerFn("str-replace-regex", 0x20000D, (ctx, args) -> MeowText.of(toStr(ctx, arg(args, 0)).replaceAll(toStr(ctx, arg(args, 1)), toStr(ctx, arg(args, 2)))));
        registerFn("str-split", 0x20000E, (ctx, args) -> {
            String s = toStr(ctx, arg(args, 0));
            String sep = toStr(ctx, arg(args, 1));
            List<MeowValue> out = new ArrayList<>();
            if (s.isEmpty()) return new MeowList(out);
            for (String part : s.split(Pattern.quote(sep), -1)) {
                out.add(MeowText.of(part));
            }
            return new MeowList(out);
        });
        registerFn("str-join", 0x20000F, (ctx, args) -> {
            String sep = toStr(ctx, arg(args, 0));
            MeowList list = asList(arg(args, 1));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < list.values().size(); i++) {
                if (i > 0) sb.append(sep);
                sb.append(list.values().get(i).toDisplayString(ctx));
            }
            return MeowText.of(sb.toString());
        });
        registerFn("str-regex-find", 0x200010, (ctx, args) -> {
            String text = toStr(ctx, arg(args, 0));
            String regex = toStr(ctx, arg(args, 1));
            int group = args.size() >= 3 ? (int) toLong(ctx, args.get(2)) : 0;
            Matcher m = Pattern.compile(regex).matcher(text);
            if (m.find()) {
                String found = m.group(group);
                return found != null ? MeowText.of(found) : MeowUnit.UNIT;
            }
            return MeowUnit.UNIT;
        });
        registerFn("str-regex-match?", 0x200011, (ctx, args) -> {
            String text = toStr(ctx, arg(args, 0));
            String regex = toStr(ctx, arg(args, 1));
            return MeowBoolValue.of(Pattern.compile(regex).matcher(text).find());
        });
        registerFn("uuid-v3", 0x200012, (ctx, args) -> {
            String seed = toStr(ctx, arg(args, 0));
            UUID uuid = UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8));
            return MeowText.of(uuid.toString().replace("-", ""));
        });
        registerFn("sha1-file", 0x200013, (ctx, args) -> {
            Path p = Path.of(toStr(ctx, arg(args, 0)));
            if (!Files.isRegularFile(p)) return MeowUnit.UNIT;
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-1");
                try (InputStream in = Files.newInputStream(p)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
                }
                byte[] digest = md.digest();
                StringBuilder hex = new StringBuilder(digest.length * 2);
                for (byte b : digest) hex.append(String.format("%02x", b));
                return MeowText.of(hex.toString());
            } catch (Exception e) {
                throw new RuntimeException("sha1-file failed: " + e.getMessage(), e);
            }
        });

        // Lists
        registerFn("list", 0x300001, (ctx, args) -> new MeowList(args));
        registerFn("list-len", 0x300002, (ctx, args) -> new MeowIntegerValue(asList(arg(args, 0)).values().size()));
        registerFn("list-get", 0x300003, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            int idx = (int) toLong(ctx, arg(args, 1));
            if (idx < 0 || idx >= list.size()) {
                return args.size() >= 3 ? args.get(2) : MeowUnit.UNIT;
            }
            return list.get(idx);
        });
        registerFn("list-set!", 0x300004, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            int idx = (int) toLong(ctx, arg(args, 1));
            MeowValue val = arg(args, 2);
            list.set(idx, val);
            return val;
        });
        registerFn("list-push!", 0x300005, (ctx, args) -> {
            MeowList list = asList(arg(args, 0));
            for (int i = 1; i < args.size(); i++) list.values().add(args.get(i));
            return list;
        });
        registerFn("list-pop!", 0x300006, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            return list.isEmpty() ? MeowUnit.UNIT : list.remove(list.size() - 1);
        });
        registerFn("list-remove!", 0x300007, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            int idx = (int) toLong(ctx, arg(args, 1));
            return (idx >= 0 && idx < list.size()) ? list.remove(idx) : MeowUnit.UNIT;
        });
        registerFn("list-clear!", 0x300008, (ctx, args) -> {
            MeowList list = asList(arg(args, 0));
            list.values().clear();
            return list;
        });
        registerFn("list-contains?", 0x300009, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            MeowValue needle = arg(args, 1);
            for (MeowValue v : list) {
                if (valuesEqual(ctx, v, needle)) return MeowBoolValue.TRUE;
            }
            return MeowBoolValue.FALSE;
        });
        registerFn("list-slice", 0x30000A, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            int start = Math.max(0, Math.min(list.size(), (int) toLong(ctx, arg(args, 1))));
            int end = args.size() >= 3 ? Math.max(start, Math.min(list.size(), (int) toLong(ctx, args.get(2)))) : list.size();
            return new MeowList(list.subList(start, end));
        });
        registerFn("list-concat", 0x30000B, (ctx, args) -> {
            List<MeowValue> out = new ArrayList<>();
            for (MeowValue v : args) {
                if (v instanceof MeowList l) out.addAll(l.values());
            }
            return new MeowList(out);
        });
        registerFn("list-copy", 0x30000C, (ctx, args) -> new MeowList(asList(arg(args, 0)).values()));
        registerFn("list-map", 0x30000D, (ctx, args) -> {
            MeowList list = asList(arg(args, 0));
            MeowFunction fn = asFn(arg(args, 1));
            List<MeowValue> out = new ArrayList<>(list.values().size());
            for (MeowValue item : list.values()) {
                out.add(fn.applyValues(ctx, List.of(item)));
            }
            return new MeowList(out);
        });
        registerFn("list-filter", 0x30000E, (ctx, args) -> {
            MeowList list = asList(arg(args, 0));
            MeowFunction pred = asFn(arg(args, 1));
            List<MeowValue> out = new ArrayList<>();
            for (MeowValue item : list.values()) {
                if (MeowBoolValue.isTruthy(pred.applyValues(ctx, List.of(item)))) {
                    out.add(item);
                }
            }
            return new MeowList(out);
        });
        registerFn("list-find", 0x30000F, (ctx, args) -> {
            MeowList list = asList(arg(args, 0));
            MeowFunction pred = asFn(arg(args, 1));
            for (MeowValue item : list.values()) {
                if (MeowBoolValue.isTruthy(pred.applyValues(ctx, List.of(item)))) {
                    return item;
                }
            }
            return MeowUnit.UNIT;
        });
        registerFn("list-sort", 0x300010, (ctx, args) -> {
            List<MeowValue> copy = new ArrayList<>(asList(arg(args, 0)).values());
            if (args.size() >= 2) {
                MeowFunction cmp = asFn(args.get(1));
                copy.sort((a, b) -> (int) toLong(ctx, cmp.applyValues(ctx, List.of(a, b))));
            } else {
                copy.sort((a, b) -> compareValues(ctx, a, b));
            }
            return new MeowList(copy);
        });
        registerFn("list-reverse", 0x300011, (ctx, args) -> {
            List<MeowValue> copy = new ArrayList<>(asList(arg(args, 0)).values());
            Collections.reverse(copy);
            return new MeowList(copy);
        });
        registerFn("list-index-of", 0x300012, (ctx, args) -> {
            List<MeowValue> list = asList(arg(args, 0)).values();
            MeowValue needle = arg(args, 1);
            for (int i = 0; i < list.size(); i++) {
                if (valuesEqual(ctx, list.get(i), needle)) return new MeowIntegerValue(i);
            }
            return new MeowIntegerValue(-1);
        });

        // Maps
        registerFn("map", 0x400001, (ctx, args) -> {
            MeowMap m = new MeowMap();
            for (int i = 0; i + 1 < args.size(); i += 2) {
                m.entries().put(toStr(ctx, args.get(i)), args.get(i + 1));
            }
            return m;
        });
        registerFn("map-get", 0x400002, (ctx, args) -> {
            MeowValue first = arg(args, 0);
            MeowValue def = args.size() >= 3 ? args.get(2) : MeowUnit.UNIT;
            if (!(first instanceof MeowMap m)) return def;
            String k = toStr(ctx, arg(args, 1));
            return m.entries().getOrDefault(k, def);
        });
        registerFn("map-set!", 0x400003, (ctx, args) -> {
            MeowMap m = asMap(arg(args, 0));
            String k = toStr(ctx, arg(args, 1));
            MeowValue v = arg(args, 2);
            m.entries().put(k, v);
            return v;
        });
        registerFn("map-has?", 0x400004, (ctx, args) -> {
            MeowValue first = arg(args, 0);
            if (!(first instanceof MeowMap m)) return MeowBoolValue.FALSE;
            return MeowBoolValue.of(m.entries().containsKey(toStr(ctx, arg(args, 1))));
        });
        registerFn("map-del!", 0x400005, (ctx, args) -> {
            MeowMap m = asMap(arg(args, 0));
            MeowValue removed = m.entries().remove(toStr(ctx, arg(args, 1)));
            return removed == null ? MeowUnit.UNIT : removed;
        });
        registerFn("map-keys", 0x400006, (ctx, args) -> {
            MeowMap m = asMap(arg(args, 0));
            List<MeowValue> keys = new ArrayList<>();
            synchronized (m.entries()) {
                for (String k : m.entries().keySet()) keys.add(MeowText.of(k));
            }
            return new MeowList(keys);
        });
        registerFn("map-values", 0x400007, (ctx, args) -> {
            MeowMap m = asMap(arg(args, 0));
            synchronized (m.entries()) {
                return new MeowList(new ArrayList<>(m.entries().values()));
            }
        });
        registerFn("map-len", 0x400008, (ctx, args) -> new MeowIntegerValue(asMap(arg(args, 0)).entries().size()));
        registerFn("map-clear!", 0x400009, (ctx, args) -> {
            MeowMap m = asMap(arg(args, 0));
            m.entries().clear();
            return m;
        });
        registerFn("map-merge!", 0x40000A, (ctx, args) -> {
            MeowMap target = asMap(arg(args, 0));
            for (int i = 1; i < args.size(); i++) {
                if (args.get(i) instanceof MeowMap src) {
                    synchronized (src.entries()) {
                        target.entries().putAll(src.entries());
                    }
                }
            }
            return target;
        });

        // JSON
        registerFn("json-parse", 0x500001, (ctx, args) -> {
            String raw = toStr(ctx, arg(args, 0));
            JsonElement el = JsonParser.parseString(raw);
            return fromJson(el);
        });
        registerFn("json-stringify", 0x500002, (ctx, args) -> {
            JsonElement el = toJson(ctx, arg(args, 0));
            return MeowText.of(PRETTY_GSON.toJson(el));
        });
    }

    public static MeowValue fromJson(JsonElement el) {
        if (el == null || el.isJsonNull()) return MeowUnit.UNIT;
        if (el.isJsonPrimitive()) {
            JsonPrimitive p = el.getAsJsonPrimitive();
            if (p.isBoolean()) return MeowBoolValue.of(p.getAsBoolean());
            if (p.isNumber()) {
                double d = p.getAsDouble();
                if (d == Math.rint(d) && !Double.isInfinite(d)) {
                    return new MeowIntegerValue(p.getAsLong());
                }
                return MeowText.of(p.getAsString());
            }
            return MeowText.of(p.getAsString());
        }
        if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            List<MeowValue> list = new ArrayList<>(arr.size());
            for (JsonElement item : arr) list.add(fromJson(item));
            return new MeowList(list);
        }
        if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            MeowMap map = new MeowMap();
            for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                map.entries().put(e.getKey(), fromJson(e.getValue()));
            }
            return map;
        }
        return MeowUnit.UNIT;
    }

    public static JsonElement toJson(MeowContext ctx, MeowValue v) {
        if (v == null || v == MeowUnit.UNIT) return JsonNull.INSTANCE;
        if (v instanceof MeowBoolValue b) return new JsonPrimitive(b.value());
        if (v instanceof MeowIntegerValue(long n)) return new JsonPrimitive(n);
        if (v instanceof MeowText t) return new JsonPrimitive(t.text());
        if (v instanceof MeowList l) {
            JsonArray arr = new JsonArray();
            for (MeowValue item : l.values()) arr.add(toJson(ctx, item));
            return arr;
        }
        if (v instanceof MeowMap m) {
            JsonObject obj = new JsonObject();
            synchronized (m.entries()) {
                for (Map.Entry<String, MeowValue> e : m.entries().entrySet()) {
                    obj.add(e.getKey(), toJson(ctx, e.getValue()));
                }
            }
            return obj;
        }
        return new JsonPrimitive(v.toDisplayString(ctx));
    }

    public static MeowValue arg(List<MeowValue> args, int idx) {
        if (idx >= args.size()) {
            throw new IllegalArgumentException("Missing argument at index " + idx + " (got " + args.size() + ")");
        }
        return args.get(idx);
    }

    public static String toStr(MeowContext ctx, MeowValue v) {
        if (v == null || v == MeowUnit.UNIT) return "";
        return v.toDisplayString(ctx);
    }

    public static long toLong(MeowContext ctx, MeowValue v) {
        if (v instanceof MeowIntegerValue(long n)) return n;
        if (v instanceof MeowBoolValue b) return b.value() ? 1L : 0L;
        String s = toStr(ctx, v).trim();
        if (s.isEmpty()) return 0L;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return (long) Double.parseDouble(s);
        }
    }

    public static MeowList asList(MeowValue v) {
        if (v instanceof MeowList l) return l;
        throw new IllegalArgumentException("Expected list, got " + v);
    }

    public static MeowMap asMap(MeowValue v) {
        if (v instanceof MeowMap m) return m;
        throw new IllegalArgumentException("Expected map, got " + v);
    }

    public static MeowFunction asFn(MeowValue v) {
        if (v instanceof MeowFunction f) return f;
        throw new IllegalArgumentException("Expected function, got " + v);
    }

    public static boolean valuesEqual(MeowContext ctx, MeowValue a, MeowValue b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a instanceof MeowIntegerValue(long x) && b instanceof MeowIntegerValue(long y)) return x == y;
        if (a instanceof MeowBoolValue x && b instanceof MeowBoolValue y) return x.value() == y.value();
        if (a instanceof MeowText x && b instanceof MeowText y) return x.text().equals(y.text());
        return Objects.equals(a, b);
    }

    public static int compareValues(MeowContext ctx, MeowValue a, MeowValue b) {
        if (a instanceof MeowIntegerValue(long x) && b instanceof MeowIntegerValue(long y)) {
            return Long.compare(x, y);
        }
        return toStr(ctx, a).compareTo(toStr(ctx, b));
    }

    private CoreStdlib() {}
}
