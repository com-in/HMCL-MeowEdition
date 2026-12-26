/*
 * SPDX-FileCopyrightText: Copyright (C) 2025 Glavo
 * SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
 * SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Modified on 2026-12-18 for HMCL-Meow (Hello Minecraft! Launcher Meow Edition).
 * Subject to the Additional Terms for Hello Minecraft! Launcher; see LICENSE.
 */
package org.glavo.meow;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.glavo.meow.ast.MeowExpression;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length >= 2 && "--dump".equals(args[0])) {
            dumpDocx(Path.of(args[1]));
            return;
        }

        List<String> files;
        List<String> scriptArgs = List.of();
        if (args.length == 0) {
            Path defaultMain = Path.of("hmcl", "main.docx");
            if (Files.isRegularFile(defaultMain)) {
                files = List.of(defaultMain.toString());
            } else {
                System.err.println("Usage: java -jar hmcl-meow.jar <file.docx> [args...]");
                System.err.println("   or: java -jar hmcl-meow.jar --dump <file.docx>");
                return;
            }
        } else {
            files = List.of(args[0]);
            if (args.length > 1) {
                scriptArgs = Arrays.asList(args).subList(1, args.length);
            }
        }

        Terminal terminal = null;
        try {
            terminal = TerminalBuilder.builder()
                    .system(true)
                    .dumb(true)
                    .build();
            Terminal toClose = terminal;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { toClose.close(); } catch (IOException ignored) {}
            }));
        } catch (Throwable ignored) {}

        try {
            MeowContext context = new MeowContext(terminal, scriptArgs);
            for (String file : files) {
                context.evalFile(Path.of(file));
            }
        } finally {
            if (Meow.DEBUG) {
                if (terminal != null) terminal.writer().println(MeowSymbolMap.INSTANCE);
                else System.out.println(MeowSymbolMap.INSTANCE);
            }
        }
    }

    private static void dumpDocx(Path file) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(Files.newInputStream(file))) {
            int idx = 0;
            for (XWPFParagraph p : doc.getParagraphs()) {
                MeowExpression expr = MeowParser.parse(p.getRuns(), true);
                String dbg = expr.toDebugString();
                if (!"[]".equals(dbg)) {
                    System.out.println("[" + (++idx) + "] " + dbg);
                }
            }
        }
    }
}
