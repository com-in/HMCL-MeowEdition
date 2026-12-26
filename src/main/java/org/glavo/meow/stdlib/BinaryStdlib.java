// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.stdlib;

import org.glavo.meow.MeowContext;
import org.glavo.meow.value.*;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.*;

import static org.glavo.meow.stdlib.CoreStdlib.*;
import static org.glavo.meow.stdlib.MeowStdlibRegistry.registerFn;

public final class BinaryStdlib {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static void registerAll() {
        registerFn("zip-read-text", 0x620001, (ctx, args) -> {
            Path zipPath = Path.of(toStr(ctx, arg(args, 0)));
            String entryName = toStr(ctx, arg(args, 1));
            if (!Files.isRegularFile(zipPath)) return MeowUnit.UNIT;
            try (ZipFile zf = new ZipFile(zipPath.toFile(), StandardCharsets.UTF_8)) {
                ZipEntry e = zf.getEntry(entryName);
                if (e == null) return MeowUnit.UNIT;
                try (InputStream in = zf.getInputStream(e)) {
                    return MeowText.of(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            } catch (Exception e) {
                return MeowUnit.UNIT;
            }
        });

        registerFn("zip-extract-entry", 0x620002, (ctx, args) -> {
            Path zipPath = Path.of(toStr(ctx, arg(args, 0)));
            String entryName = toStr(ctx, arg(args, 1));
            Path dest = Path.of(toStr(ctx, arg(args, 2)));
            if (!Files.isRegularFile(zipPath)) return MeowBoolValue.FALSE;
            try (ZipFile zf = new ZipFile(zipPath.toFile(), StandardCharsets.UTF_8)) {
                ZipEntry e = zf.getEntry(entryName);
                if (e == null) return MeowBoolValue.FALSE;
                if (dest.getParent() != null) Files.createDirectories(dest.getParent());
                try (InputStream in = zf.getInputStream(e)) {
                    Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
                }
                return MeowBoolValue.TRUE;
            } catch (Exception e) {
                return MeowBoolValue.FALSE;
            }
        });

        registerFn("zip-list", 0x620003, (ctx, args) -> {
            Path zipPath = Path.of(toStr(ctx, arg(args, 0)));
            List<MeowValue> out = new ArrayList<>();
            if (!Files.isRegularFile(zipPath)) return new MeowList(out);
            try (ZipFile zf = new ZipFile(zipPath.toFile(), StandardCharsets.UTF_8)) {
                Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) {
                    out.add(MeowText.of(en.nextElement().getName()));
                }
            } catch (Exception ignored) {}
            return new MeowList(out);
        });

        registerFn("zip-create", 0x620004, (ctx, args) -> {
            Path srcDir = args.get(0) == MeowUnit.UNIT ? null : Path.of(toStr(ctx, args.get(0)));
            Path destZip = Path.of(toStr(ctx, arg(args, 1)));
            MeowMap extraFiles = (args.size() >= 3 && args.get(2) instanceof MeowMap m) ? m : null;
            String basePrefix = args.size() >= 4 ? toStr(ctx, args.get(3)) : "";
            try {
                if (destZip.getParent() != null) Files.createDirectories(destZip.getParent());
                try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(destZip), StandardCharsets.UTF_8)) {
                    if (srcDir != null && Files.isDirectory(srcDir)) {
                        try (Stream<Path> walk = Files.walk(srcDir)) {
                            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                                String rel = srcDir.relativize(p).toString().replace('\\', '/');
                                String entryPath = basePrefix.isEmpty() ? rel : basePrefix + "/" + rel;
                                zos.putNextEntry(new ZipEntry(entryPath));
                                Files.copy(p, zos);
                                zos.closeEntry();
                            }
                        }
                    }
                    if (extraFiles != null) {
                        synchronized (extraFiles.entries()) {
                            for (var e : extraFiles.entries().entrySet()) {
                                zos.putNextEntry(new ZipEntry(e.getKey()));
                                zos.write(toStr(ctx, e.getValue()).getBytes(StandardCharsets.UTF_8));
                                zos.closeEntry();
                            }
                        }
                    }
                }
                return MeowBoolValue.TRUE;
            } catch (IOException e) {
                throw new UncheckedIOException("zip-create failed: " + e.getMessage(), e);
            }
        });

        // Generic Binary Named-Tag (NBT) reader (auto-detects GZip)
        registerFn("nbt-read", 0x620005, (ctx, args) -> {
            Path file = Path.of(toStr(ctx, arg(args, 0)));
            if (!Files.isRegularFile(file)) return MeowUnit.UNIT;
            try {
                byte[] raw = Files.readAllBytes(file);
                InputStream in = new ByteArrayInputStream(raw);
                if (raw.length >= 2 && (raw[0] & 0xFF) == 0x1F && (raw[1] & 0xFF) == 0x8B) {
                    in = new GZIPInputStream(in);
                }
                try (DataInputStream dis = new DataInputStream(new BufferedInputStream(in))) {
                    int rootType = dis.readUnsignedByte();
                    if (rootType == 0) return MeowUnit.UNIT;
                    String rootName = dis.readUTF();
                    MeowValue val = readNbtPayload(dis, rootType);
                    MeowMap root = new MeowMap();
                    root.entries().put("type", new MeowIntegerValue(rootType));
                    root.entries().put("name", MeowText.of(rootName));
                    root.entries().put("value", val);
                    return root;
                }
            } catch (Exception e) {
                return MeowUnit.UNIT;
            }
        });

        registerFn("sys-free-mem-mb", 0x620006, (ctx, args) -> {
            try {
                var bean = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
                return new MeowIntegerValue(bean.getFreeMemorySize() / (1024L * 1024L));
            } catch (Throwable t) {
                return new MeowIntegerValue(4096L);
            }
        });

        // Generic sprite crop + optional second layer overlay (e.g., 8x8 pixel face + hat overlay)
        registerFn("img-crop-overlay", 0x620007, (ctx, args) -> {
            Path src = Path.of(toStr(ctx, arg(args, 0)));
            Path dest = Path.of(toStr(ctx, arg(args, 1)));
            int x = (int) toLong(ctx, arg(args, 2));
            int y = (int) toLong(ctx, arg(args, 3));
            int w = (int) toLong(ctx, arg(args, 4));
            int h = (int) toLong(ctx, arg(args, 5));
            int outSize = (int) toLong(ctx, arg(args, 6));
            int ox = args.size() >= 8 ? (int) toLong(ctx, args.get(7)) : -1;
            int oy = args.size() >= 9 ? (int) toLong(ctx, args.get(8)) : -1;
            try {
                BufferedImage img = ImageIO.read(src.toFile());
                if (img == null) return MeowBoolValue.FALSE;
                BufferedImage out = new BufferedImage(outSize, outSize, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(img, 0, 0, outSize, outSize, x, y, x + w, y + h, null);
                if (ox >= 0 && oy >= 0 && ox + w <= img.getWidth() && oy + h <= img.getHeight()) {
                    g.drawImage(img, 0, 0, outSize, outSize, ox, oy, ox + w, oy + h, null);
                }
                g.dispose();
                if (dest.getParent() != null) Files.createDirectories(dest.getParent());
                ImageIO.write(out, "png", dest.toFile());
                return MeowBoolValue.TRUE;
            } catch (Exception e) {
                return MeowBoolValue.FALSE;
            }
        });

        // Generic VarInt-framed TCP status probe (sends handshake + status frame, returns UTF-8 string + latency)
        registerFn("tcp-varint-query", 0x620008, (ctx, args) -> {
            String host = toStr(ctx, arg(args, 0));
            int port = (int) toLong(ctx, arg(args, 1));
            int proto = (int) toLong(ctx, arg(args, 2));
            int timeoutMs = args.size() >= 4 ? (int) toLong(ctx, args.get(3)) : 3000;
            MeowMap res = new MeowMap();
            long t0 = System.currentTimeMillis();
            try (Socket sock = new Socket()) {
                sock.connect(new InetSocketAddress(host, port), timeoutMs);
                sock.setSoTimeout(timeoutMs);
                DataOutputStream out = new DataOutputStream(sock.getOutputStream());
                DataInputStream in = new DataInputStream(sock.getInputStream());

                // Build frame 0: [packetId=0, varint(proto), string(host), uint16(port), varint(1)]
                ByteArrayOutputStream hs = new ByteArrayOutputStream();
                DataOutputStream hsOut = new DataOutputStream(hs);
                writeVarInt(hsOut, 0);
                writeVarInt(hsOut, proto);
                byte[] hb = host.getBytes(StandardCharsets.UTF_8);
                writeVarInt(hsOut, hb.length);
                hsOut.write(hb);
                hsOut.writeShort(port);
                writeVarInt(hsOut, 1);

                byte[] hsBytes = hs.toByteArray();
                writeVarInt(out, hsBytes.length);
                out.write(hsBytes);
                // Frame 1: [len=1, packetId=0]
                out.writeByte(1);
                out.writeByte(0);
                out.flush();

                readVarInt(in); // total packet len
                int pid = readVarInt(in);
                int strLen = readVarInt(in);
                byte[] payload = in.readNBytes(Math.min(strLen, 1024 * 1024));
                long latency = System.currentTimeMillis() - t0;

                res.entries().put("ok", MeowBoolValue.TRUE);
                res.entries().put("packetId", new MeowIntegerValue(pid));
                res.entries().put("latencyMs", new MeowIntegerValue(latency));
                res.entries().put("body", MeowText.of(new String(payload, StandardCharsets.UTF_8)));
            } catch (Exception e) {
                res.entries().put("ok", MeowBoolValue.FALSE);
                res.entries().put("error", MeowText.of(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
            }
            return res;
        });

        // Generic UDP Multicast Discovery Listener
        registerFn("udp-multicast-listen", 0x620009, (ctx, args) -> {
            String groupIp = toStr(ctx, arg(args, 0));
            int port = (int) toLong(ctx, arg(args, 1));
            int timeoutMs = (int) toLong(ctx, arg(args, 2));
            List<MeowValue> found = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            try (MulticastSocket sock = new MulticastSocket(port)) {
                InetAddress group = InetAddress.getByName(groupIp);
                try {
                    sock.joinGroup(new InetSocketAddress(group, port), null);
                } catch (Exception e) {
                    @SuppressWarnings("deprecation")
                    Runnable fallback = () -> { try { sock.joinGroup(group); } catch (IOException ignored) {} };
                    fallback.run();
                }
                sock.setSoTimeout(350);
                long deadline = System.currentTimeMillis() + timeoutMs;
                byte[] buf = new byte[2048];
                while (System.currentTimeMillis() < deadline) {
                    try {
                        DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                        sock.receive(pkt);
                        String txt = new String(pkt.getData(), pkt.getOffset(), pkt.getLength(), StandardCharsets.UTF_8);
                        String host = pkt.getAddress().getHostAddress();
                        String key = host + "|" + txt;
                        if (seen.add(key)) {
                            MeowMap item = new MeowMap();
                            item.entries().put("host", MeowText.of(host));
                            item.entries().put("text", MeowText.of(txt));
                            found.add(item);
                        }
                    } catch (SocketTimeoutException ignored) {}
                }
            } catch (Exception ignored) {}
            return new MeowList(found);
        });

        registerFn("http-set-proxy!", 0x62000A, (ctx, args) -> {
            String type = toStr(ctx, arg(args, 0)).toLowerCase(Locale.ROOT);
            String host = args.size() >= 2 ? toStr(ctx, args.get(1)).trim() : "";
            int port = args.size() >= 3 ? (int) toLong(ctx, args.get(2)) : 0;
            IoStdlib.configureProxy(type, host, port);
            return MeowBoolValue.TRUE;
        });

        registerFn("base64-decode", 0x62000B, (ctx, args) -> {
            byte[] decoded = Base64.getDecoder().decode(toStr(ctx, arg(args, 0)).trim());
            return MeowText.of(new String(decoded, StandardCharsets.UTF_8));
        });

        registerFn("base64-encode", 0x62000C, (ctx, args) ->
                MeowText.of(Base64.getEncoder().encodeToString(toStr(ctx, arg(args, 0)).getBytes(StandardCharsets.UTF_8))));

        registerFn("format-time", 0x62000D, (ctx, args) -> {
            long ms = toLong(ctx, arg(args, 0));
            if (ms <= 0) return MeowText.of("-");
            return MeowText.of(TIME_FMT.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())));
        });
    }

    private static MeowValue readNbtPayload(DataInputStream dis, int type) throws IOException {
        return switch (type) {
            case 1 -> new MeowIntegerValue(dis.readByte());
            case 2 -> new MeowIntegerValue(dis.readShort());
            case 3 -> new MeowIntegerValue(dis.readInt());
            case 4 -> new MeowIntegerValue(dis.readLong());
            case 5 -> MeowText.of(Float.toString(dis.readFloat()));
            case 6 -> MeowText.of(Double.toString(dis.readDouble()));
            case 7 -> {
                int len = dis.readInt();
                byte[] arr = dis.readNBytes(len);
                MeowMap m = new MeowMap();
                m.entries().put("_nbtType", new MeowIntegerValue(7));
                m.entries().put("length", new MeowIntegerValue(arr.length));
                yield m;
            }
            case 8 -> MeowText.of(dis.readUTF());
            case 9 -> {
                int elemType = dis.readUnsignedByte();
                int len = dis.readInt();
                List<MeowValue> list = new ArrayList<>(Math.min(len, 1024));
                for (int i = 0; i < len; i++) {
                    MeowValue el = readNbtPayload(dis, elemType);
                    if (i < 512) list.add(el);
                }
                yield new MeowList(list);
            }
            case 10 -> {
                MeowMap compound = new MeowMap();
                while (true) {
                    int childType = dis.readUnsignedByte();
                    if (childType == 0) break;
                    String childName = dis.readUTF();
                    MeowValue childVal = readNbtPayload(dis, childType);
                    compound.entries().put(childName, childVal);
                }
                yield compound;
            }
            case 11 -> {
                int len = dis.readInt();
                List<MeowValue> list = new ArrayList<>(Math.min(len, 256));
                for (int i = 0; i < len; i++) {
                    int v = dis.readInt();
                    if (i < 256) list.add(new MeowIntegerValue(v));
                }
                yield new MeowList(list);
            }
            case 12 -> {
                int len = dis.readInt();
                List<MeowValue> list = new ArrayList<>(Math.min(len, 256));
                for (int i = 0; i < len; i++) {
                    long v = dis.readLong();
                    if (i < 256) list.add(new MeowIntegerValue(v));
                }
                yield new MeowList(list);
            }
            default -> MeowUnit.UNIT;
        };
    }

    private static void writeVarInt(DataOutputStream out, int value) throws IOException {
        int v = value;
        while ((v & ~0x7F) != 0) {
            out.writeByte((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        out.writeByte(v);
    }

    private static int readVarInt(DataInputStream in) throws IOException {
        int numRead = 0;
        int result = 0;
        byte read;
        do {
            read = in.readByte();
            result |= (read & 0x7F) << (7 * numRead);
            numRead++;
            if (numRead > 5) throw new IOException("VarInt too big");
        } while ((read & 0x80) != 0);
        return result;
    }

    private BinaryStdlib() {}
}
