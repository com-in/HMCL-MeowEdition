// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.stdlib;

import org.glavo.meow.MeowContext;
import org.glavo.meow.value.*;

import java.awt.Desktop;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.glavo.meow.stdlib.CoreStdlib.*;
import static org.glavo.meow.stdlib.MeowStdlibRegistry.registerFn;

public final class IoStdlib {
    private static volatile HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public static void configureProxy(String type, String host, int port) {
        if ("http".equals(type) && !host.isEmpty() && port > 0) {
            HTTP = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.ALWAYS)
                    .connectTimeout(Duration.ofSeconds(15))
                    .proxy(java.net.ProxySelector.of(new java.net.InetSocketAddress(host, port)))
                    .build();
        } else {
            HTTP = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.ALWAYS)
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();
        }
    }

    public static void registerAll() {
        // File System
        registerFn("fs-exists?", 0x600001, (ctx, args) -> MeowBoolValue.of(Files.exists(Path.of(toStr(ctx, arg(args, 0))))));
        registerFn("fs-is-dir?", 0x600002, (ctx, args) -> MeowBoolValue.of(Files.isDirectory(Path.of(toStr(ctx, arg(args, 0))))));
        registerFn("fs-is-file?", 0x600003, (ctx, args) -> MeowBoolValue.of(Files.isRegularFile(Path.of(toStr(ctx, arg(args, 0))))));
        registerFn("fs-mkdirs", 0x600004, (ctx, args) -> {
            try {
                Path p = Path.of(toStr(ctx, arg(args, 0)));
                Files.createDirectories(p);
                return MeowText.of(p.toAbsolutePath().toString());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        registerFn("fs-read-text", 0x600005, (ctx, args) -> {
            try {
                return MeowText.of(Files.readString(Path.of(toStr(ctx, arg(args, 0))), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        registerFn("fs-write-text", 0x600006, (ctx, args) -> {
            try {
                Path p = Path.of(toStr(ctx, arg(args, 0)));
                if (p.getParent() != null) Files.createDirectories(p.getParent());
                Files.writeString(p, toStr(ctx, arg(args, 1)), StandardCharsets.UTF_8);
                return MeowBoolValue.TRUE;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        registerFn("fs-list", 0x600007, (ctx, args) -> {
            Path p = Path.of(toStr(ctx, arg(args, 0)));
            if (!Files.isDirectory(p)) return new MeowList();
            List<MeowValue> out = new ArrayList<>();
            try (Stream<Path> s = Files.list(p)) {
                s.sorted().forEach(child -> out.add(MeowText.of(child.getFileName().toString())));
            } catch (IOException e) {
                return new MeowList();
            }
            return new MeowList(out);
        });
        registerFn("fs-delete", 0x600008, (ctx, args) -> {
            Path p = Path.of(toStr(ctx, arg(args, 0)));
            if (!Files.exists(p)) return MeowBoolValue.FALSE;
            try {
                deleteRecursively(p);
                return MeowBoolValue.TRUE;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        registerFn("fs-size", 0x600009, (ctx, args) -> {
            try {
                Path p = Path.of(toStr(ctx, arg(args, 0)));
                return new MeowIntegerValue(Files.isRegularFile(p) ? Files.size(p) : -1L);
            } catch (IOException e) {
                return new MeowIntegerValue(-1L);
            }
        });
        registerFn("fs-copy", 0x60000A, (ctx, args) -> {
            try {
                Path src = Path.of(toStr(ctx, arg(args, 0)));
                Path dst = Path.of(toStr(ctx, arg(args, 1)));
                if (dst.getParent() != null) Files.createDirectories(dst.getParent());
                Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
                return MeowBoolValue.TRUE;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        registerFn("fs-move", 0x60000B, (ctx, args) -> {
            try {
                Path src = Path.of(toStr(ctx, arg(args, 0)));
                Path dst = Path.of(toStr(ctx, arg(args, 1)));
                if (dst.getParent() != null) Files.createDirectories(dst.getParent());
                Files.move(src, dst, StandardCopyOption.REPLACE_EXISTING);
                return MeowBoolValue.TRUE;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        registerFn("fs-dir-size", 0x60000C, (ctx, args) -> {
            Path p = Path.of(toStr(ctx, arg(args, 0)));
            if (!Files.exists(p)) return new MeowIntegerValue(0L);
            try (Stream<Path> walk = Files.walk(p)) {
                long total = walk.filter(Files::isRegularFile).mapToLong(f -> {
                    try { return Files.size(f); } catch (IOException e) { return 0L; }
                }).sum();
                return new MeowIntegerValue(total);
            } catch (IOException e) {
                return new MeowIntegerValue(0L);
            }
        });

        // Paths
        registerFn("path-join", 0x600010, (ctx, args) -> {
            if (args.isEmpty()) return MeowText.of("");
            Path p = Path.of(toStr(ctx, args.get(0)));
            for (int i = 1; i < args.size(); i++) {
                String seg = toStr(ctx, args.get(i));
                if (!seg.isEmpty()) p = p.resolve(seg);
            }
            return MeowText.of(p.toString());
        });
        registerFn("path-parent", 0x600011, (ctx, args) -> {
            Path parent = Path.of(toStr(ctx, arg(args, 0))).toAbsolutePath().getParent();
            return parent == null ? MeowUnit.UNIT : MeowText.of(parent.toString());
        });
        registerFn("path-name", 0x600012, (ctx, args) -> {
            Path fn = Path.of(toStr(ctx, arg(args, 0))).getFileName();
            return fn == null ? MeowText.of("") : MeowText.of(fn.toString());
        });
        registerFn("path-abs", 0x600013, (ctx, args) -> MeowText.of(Path.of(toStr(ctx, arg(args, 0))).toAbsolutePath().normalize().toString()));
        registerFn("path-sep", 0x600014, (ctx, args) -> MeowText.of(File.pathSeparator));

        // Zip extraction (with optional exclude prefixes & allowed extensions)
        registerFn("zip-extract", 0x600020, (ctx, args) -> {
            Path zipPath = Path.of(toStr(ctx, arg(args, 0)));
            Path destDir = Path.of(toStr(ctx, arg(args, 1))).toAbsolutePath().normalize();
            List<String> excludes = new ArrayList<>();
            if (args.size() >= 3 && args.get(2) instanceof MeowList exList) {
                for (MeowValue v : exList.values()) excludes.add(toStr(ctx, v));
            }
            List<String> exts = new ArrayList<>();
            if (args.size() >= 4 && args.get(3) instanceof MeowList extList) {
                for (MeowValue v : extList.values()) exts.add(toStr(ctx, v).toLowerCase(Locale.ROOT));
            }
            int extracted = 0;
            try {
                Files.createDirectories(destDir);
                try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipPath))) {
                    ZipEntry entry;
                    while ((entry = zis.getNextEntry()) != null) {
                        String name = entry.getName();
                        if (entry.isDirectory()) continue;
                        boolean skip = false;
                        for (String ex : excludes) {
                            if (name.startsWith(ex)) {
                                skip = true;
                                break;
                            }
                        }
                        if (skip) continue;
                        if (!exts.isEmpty()) {
                            String lower = name.toLowerCase(Locale.ROOT);
                            boolean ok = false;
                            for (String ext : exts) {
                                if (lower.endsWith(ext)) {
                                    ok = true;
                                    break;
                                }
                            }
                            if (!ok) continue;
                        }
                        Path target = destDir.resolve(name).normalize();
                        if (!target.startsWith(destDir)) continue;
                        if (target.getParent() != null) Files.createDirectories(target.getParent());
                        Files.copy(zis, target, StandardCopyOption.REPLACE_EXISTING);
                        extracted++;
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException("zip-extract failed on " + zipPath + ": " + e.getMessage(), e);
            }
            return new MeowIntegerValue(extracted);
        });

        // System Info
        registerFn("sys-os", 0x610001, (ctx, args) -> {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) return MeowText.of("windows");
            if (os.contains("mac") || os.contains("darwin")) return MeowText.of("osx");
            return MeowText.of("linux");
        });
        registerFn("sys-arch", 0x610002, (ctx, args) -> {
            String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
            if (arch.contains("aarch64") || arch.contains("arm64")) return MeowText.of("arm64");
            if (arch.contains("64")) return MeowText.of("x64");
            return MeowText.of("x86");
        });
        registerFn("sys-os-version", 0x610003, (ctx, args) -> MeowText.of(System.getProperty("os.version", "")));
        registerFn("sys-env", 0x610004, (ctx, args) -> {
            String val = System.getenv(toStr(ctx, arg(args, 0)));
            return val == null ? MeowUnit.UNIT : MeowText.of(val);
        });
        registerFn("sys-prop", 0x610005, (ctx, args) -> {
            String val = System.getProperty(toStr(ctx, arg(args, 0)));
            return val == null ? MeowUnit.UNIT : MeowText.of(val);
        });
        registerFn("sys-cpu-count", 0x610006, (ctx, args) -> new MeowIntegerValue(Runtime.getRuntime().availableProcessors()));
        registerFn("sys-total-mem-mb", 0x610007, (ctx, args) -> {
            try {
                var bean = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
                return new MeowIntegerValue(bean.getTotalMemorySize() / (1024L * 1024L));
            } catch (Throwable t) {
                return new MeowIntegerValue(8192L);
            }
        });
        registerFn("sys-open-dir", 0x610008, (ctx, args) -> {
            try {
                Path p = Path.of(toStr(ctx, arg(args, 0)));
                Files.createDirectories(p);
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(p.toFile());
                    return MeowBoolValue.TRUE;
                }
            } catch (Exception ignored) {
            }
            return MeowBoolValue.FALSE;
        });
        registerFn("sys-exit", 0x610009, (ctx, args) -> {
            int code = args.isEmpty() ? 0 : (int) toLong(ctx, args.get(0));
            System.exit(code);
            return MeowUnit.UNIT;
        });
        registerFn("sys-open-url", 0x61000A, (ctx, args) -> {
            try {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(URI.create(toStr(ctx, arg(args, 0))));
                    return MeowBoolValue.TRUE;
                }
            } catch (Exception ignored) {}
            return MeowBoolValue.FALSE;
        });
        registerFn("sys-clipboard-set", 0x61000B, (ctx, args) -> {
            try {
                var sel = new java.awt.datatransfer.StringSelection(toStr(ctx, arg(args, 0)));
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
                return MeowBoolValue.TRUE;
            } catch (Exception ignored) {
                return MeowBoolValue.FALSE;
            }
        });
        registerFn("url-encode", 0x61000C, (ctx, args) ->
                MeowText.of(java.net.URLEncoder.encode(toStr(ctx, arg(args, 0)), StandardCharsets.UTF_8)));

        // HTTP & Concurrency
        registerFn("http-get", 0x700001, (ctx, args) -> {
            String url = toStr(ctx, arg(args, 0));
            int timeoutSec = args.size() >= 2 ? (int) toLong(ctx, args.get(1)) : 30;
            try {
                HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url))
                        .header("User-Agent", "HMCL-Meow/3.6 (MeowLang)")
                        .timeout(Duration.ofSeconds(timeoutSec))
                        .GET();
                if (args.size() >= 3 && args.get(2) instanceof MeowMap hdrs) {
                    synchronized (hdrs.entries()) {
                        for (var e : hdrs.entries().entrySet()) {
                            rb.header(e.getKey(), toStr(ctx, e.getValue()));
                        }
                    }
                }
                HttpResponse<String> resp = HTTP.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    throw new RuntimeException("HTTP " + resp.statusCode() + " for " + url + ": " + resp.body());
                }
                return MeowText.of(resp.body());
            } catch (Exception e) {
                throw new RuntimeException("http-get failed (" + url + "): " + e.getMessage(), e);
            }
        });

        registerFn("http-post", 0x700005, (ctx, args) -> {
            String url = toStr(ctx, arg(args, 0));
            String body = toStr(ctx, arg(args, 1));
            String contentType = args.size() >= 3 ? toStr(ctx, args.get(2)) : "application/json";
            try {
                HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url))
                        .header("User-Agent", "HMCL-Meow/3.6 (MeowLang)")
                        .header("Content-Type", contentType)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(30))
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
                if (args.size() >= 4 && args.get(3) instanceof MeowMap hdrs) {
                    synchronized (hdrs.entries()) {
                        for (var e : hdrs.entries().entrySet()) {
                            rb.header(e.getKey(), toStr(ctx, e.getValue()));
                        }
                    }
                }
                HttpResponse<String> resp = HTTP.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                MeowMap res = new MeowMap();
                res.entries().put("status", new MeowIntegerValue(resp.statusCode()));
                res.entries().put("body", MeowText.of(resp.body()));
                return res;
            } catch (Exception e) {
                throw new RuntimeException("http-post failed (" + url + "): " + e.getMessage(), e);
            }
        });

        registerFn("http-download", 0x700002, (ctx, args) -> {
            String url = toStr(ctx, arg(args, 0));
            Path dest = Path.of(toStr(ctx, arg(args, 1)));
            String expectedSha1 = (args.size() >= 3 && args.get(2) != MeowUnit.UNIT)
                    ? toStr(ctx, args.get(2)).trim().toLowerCase(Locale.ROOT)
                    : "";
            try {
                if (Files.isRegularFile(dest) && !expectedSha1.isEmpty()) {
                    if (expectedSha1.equals(sha1Hex(dest))) {
                        return MeowBoolValue.TRUE;
                    }
                }
                if (dest.getParent() != null) Files.createDirectories(dest.getParent());
                Exception lastErr = null;
                for (int attempt = 1; attempt <= 3; attempt++) {
                    Path tmp = dest.resolveSibling(dest.getFileName().toString() + ".meowtmp." + Thread.currentThread().threadId());
                    try {
                        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                                .header("User-Agent", "HMCL-Meow/1.0 (MeowLang)")
                                .timeout(Duration.ofSeconds(60))
                                .GET()
                                .build();
                        HttpResponse<Path> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofFile(tmp));
                        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                            Files.deleteIfExists(tmp);
                            throw new IOException("HTTP " + resp.statusCode());
                        }
                        if (!expectedSha1.isEmpty()) {
                            String actual = sha1Hex(tmp);
                            if (!expectedSha1.equals(actual)) {
                                Files.deleteIfExists(tmp);
                                throw new IOException("SHA-1 mismatch: expected " + expectedSha1 + " got " + actual);
                            }
                        }
                        Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
                        return MeowBoolValue.TRUE;
                    } catch (Exception e) {
                        lastErr = e;
                        try { Files.deleteIfExists(tmp); } catch (IOException ignored) {}
                    }
                }
                throw new RuntimeException("http-download failed after 3 attempts (" + url + "): " + (lastErr != null ? lastErr.getMessage() : "unknown"), lastErr);
            } catch (Exception e) {
                throw new RuntimeException("http-download error: " + e.getMessage(), e);
            }
        });

        registerFn("async", 0x700003, (ctx, args) -> {
            MeowFunction fn = asFn(arg(args, 0));
            Thread t = new Thread(() -> {
                try {
                    fn.applyValues(ctx, List.of());
                } catch (Throwable ex) {
                    ex.printStackTrace();
                }
            }, "MeowAsync");
            t.setDaemon(true);
            t.start();
            return new MeowObject("thread", t);
        });

        registerFn("pool-run", 0x700004, (ctx, args) -> {
            int threads = Math.max(1, Math.min(32, (int) toLong(ctx, arg(args, 0))));
            List<MeowValue> tasks = new ArrayList<>(asList(arg(args, 1)).values());
            MeowFunction worker = asFn(arg(args, 2));
            MeowFunction onProgress = (args.size() >= 4 && args.get(3) != MeowUnit.UNIT) ? asFn(args.get(3)) : null;

            int total = tasks.size();
            if (total == 0) {
                return new MeowMap(Map.of("total", new MeowIntegerValue(0), "failed", new MeowIntegerValue(0)));
            }
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            AtomicInteger done = new AtomicInteger(0);
            AtomicInteger failed = new AtomicInteger(0);
            List<MeowValue> errors = Collections.synchronizedList(new ArrayList<>());
            CountDownLatch latch = new CountDownLatch(total);

            for (MeowValue item : tasks) {
                pool.submit(() -> {
                    MeowValue res = MeowUnit.UNIT;
                    try {
                        res = worker.applyValues(ctx, List.of(item));
                    } catch (Throwable t) {
                        failed.incrementAndGet();
                        errors.add(MeowText.of(t.getMessage() != null ? t.getMessage() : t.toString()));
                    } finally {
                        int d = done.incrementAndGet();
                        if (onProgress != null) {
                            try {
                                onProgress.applyValues(ctx, List.of(new MeowIntegerValue(d), new MeowIntegerValue(total), res));
                            } catch (Throwable ignored) {}
                        }
                        latch.countDown();
                    }
                });
            }
            try {
                latch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                pool.shutdownNow();
            }
            MeowMap result = new MeowMap();
            result.entries().put("total", new MeowIntegerValue(total));
            result.entries().put("done", new MeowIntegerValue(done.get()));
            result.entries().put("failed", new MeowIntegerValue(failed.get()));
            result.entries().put("errors", new MeowList(errors));
            return result;
        });

        // Process Execution
        registerFn("proc-exec-capture", 0x800001, (ctx, args) -> {
            List<String> cmd = toCmdList(ctx, asList(arg(args, 0)));
            Path workDir = (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) ? Path.of(toStr(ctx, args.get(1))) : null;
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd);
                if (workDir != null && Files.isDirectory(workDir)) pb.directory(workDir.toFile());
                Process proc = pb.start();
                StringBuilder outBuf = new StringBuilder();
                StringBuilder errBuf = new StringBuilder();
                Thread tOut = new Thread(() -> readStream(proc.getInputStream(), outBuf));
                Thread tErr = new Thread(() -> readStream(proc.getErrorStream(), errBuf));
                tOut.start();
                tErr.start();
                boolean finished = proc.waitFor(15, TimeUnit.SECONDS);
                if (!finished) {
                    proc.destroyForcibly();
                }
                tOut.join(2000);
                tErr.join(2000);
                MeowMap res = new MeowMap();
                res.entries().put("exit", new MeowIntegerValue(finished ? proc.exitValue() : -1));
                res.entries().put("stdout", MeowText.of(outBuf.toString()));
                res.entries().put("stderr", MeowText.of(errBuf.toString()));
                return res;
            } catch (Exception e) {
                MeowMap res = new MeowMap();
                res.entries().put("exit", new MeowIntegerValue(-1));
                res.entries().put("stdout", MeowText.of(""));
                res.entries().put("stderr", MeowText.of(e.getMessage() != null ? e.getMessage() : e.toString()));
                return res;
            }
        });

        registerFn("proc-spawn", 0x800002, (ctx, args) -> {
            List<String> cmd = toCmdList(ctx, asList(arg(args, 0)));
            Path workDir = (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) ? Path.of(toStr(ctx, args.get(1))) : null;
            MeowFunction onLine = (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) ? asFn(args.get(2)) : null;
            MeowFunction onExit = (args.size() >= 4 && args.get(3) != MeowUnit.UNIT) ? asFn(args.get(3)) : null;
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                if (workDir != null) {
                    Files.createDirectories(workDir);
                    pb.directory(workDir.toFile());
                }
                Process proc = pb.start();
                Thread reader = new Thread(() -> {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (onLine != null) {
                                try {
                                    onLine.applyValues(ctx, List.of(MeowText.of(line)));
                                } catch (Throwable ignored) {}
                            }
                        }
                    } catch (IOException ignored) {
                    } finally {
                        int code = -1;
                        try {
                            code = proc.waitFor();
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                        }
                        if (onExit != null) {
                            try {
                                onExit.applyValues(ctx, List.of(new MeowIntegerValue(code)));
                            } catch (Throwable ignored) {}
                        }
                    }
                }, "MeowProcStream");
                reader.setDaemon(true);
                reader.start();
                return new MeowObject("process", proc);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to spawn process: " + e.getMessage(), e);
            }
        });

        registerFn("proc-kill", 0x800003, (ctx, args) -> {
            if (arg(args, 0) instanceof MeowObject obj && obj.handle() instanceof Process p) {
                p.descendants().forEach(ProcessHandle::destroyForcibly);
                p.destroyForcibly();
                return MeowBoolValue.TRUE;
            }
            return MeowBoolValue.FALSE;
        });

        registerFn("proc-alive?", 0x800004, (ctx, args) -> {
            if (arg(args, 0) instanceof MeowObject obj && obj.handle() instanceof Process p) {
                return MeowBoolValue.of(p.isAlive());
            }
            return MeowBoolValue.FALSE;
        });
    }

    private static List<String> toCmdList(MeowContext ctx, MeowList list) {
        List<String> out = new ArrayList<>(list.values().size());
        for (MeowValue v : list.values()) out.add(toStr(ctx, v));
        return out;
    }

    private static void readStream(InputStream in, StringBuilder buf) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                buf.append(line).append('\n');
            }
        } catch (IOException ignored) {}
    }

    private static String sha1Hex(Path file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder hex = new StringBuilder(40);
        for (byte b : md.digest()) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        }
    }

    private IoStdlib() {}
}
