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
import org.glavo.meow.stdlib.MeowStdlibRegistry;
import org.glavo.meow.value.MeowUnit;
import org.glavo.meow.value.MeowValue;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.terminal.Terminal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class MeowContext {

    public static final MeowContext ROOT = new MeowContext();

    static {
        for (MeowStdlibRegistry.Entry entry : MeowStdlibRegistry.allByName().values()) {
            ROOT.setValue(entry.meow(), entry.value());
        }
    }

    private final MeowContext parent;
    private final Terminal terminal;
    private final LineReader reader;
    private final Map<Meow, MeowValue> binding = new ConcurrentHashMap<>();
    private final List<String> cliArgs;
    private final Set<Path> loadedFiles;
    private volatile Path currentFile;

    // For ROOT
    private MeowContext() {
        this.parent = null;
        this.terminal = null;
        this.reader = null;
        this.cliArgs = List.of();
        this.loadedFiles = Collections.newSetFromMap(new ConcurrentHashMap<>());
    }

    public MeowContext(MeowContext parent) {
        this.parent = parent;
        this.terminal = parent.terminal;
        this.reader = parent.reader;
        this.cliArgs = parent.cliArgs;
        this.loadedFiles = parent.loadedFiles;
        this.currentFile = parent.currentFile;
    }

    public MeowContext(Terminal terminal) {
        this(terminal, List.of());
    }

    public MeowContext(Terminal terminal, List<String> cliArgs) {
        this.parent = ROOT;
        this.terminal = terminal;
        this.reader = terminal != null ? LineReaderBuilder.builder().terminal(terminal).build() : null;
        this.cliArgs = List.copyOf(cliArgs);
        this.loadedFiles = Collections.newSetFromMap(new ConcurrentHashMap<>());
    }

    public Terminal getTerminal() {
        return terminal;
    }

    public LineReader getReader() {
        return reader;
    }

    public List<String> getCliArgs() {
        return cliArgs;
    }

    public Path getCurrentFile() {
        return currentFile;
    }

    public MeowValue getValue(Meow key) {
        MeowContext context = this;
        while (context != null) {
            MeowValue value = context.binding.get(key);
            if (value != null) {
                return value;
            }
            context = context.parent;
        }
        return MeowUnit.UNIT;
    }

    public void setValue(Meow key, MeowValue value) {
        binding.put(key, value == null ? MeowUnit.UNIT : value);
    }

    public void assignValue(Meow key, MeowValue value) {
        MeowValue nonNull = value == null ? MeowUnit.UNIT : value;
        MeowContext context = this;
        while (context != null && context != ROOT) {
            if (context.binding.containsKey(key)) {
                context.binding.put(key, nonNull);
                return;
            }
            context = context.parent;
        }
        binding.put(key, nonNull);
    }

    public MeowValue evalFile(Path file) throws IOException {
        Path abs = file.toAbsolutePath().normalize();
        Path prev = this.currentFile;
        this.currentFile = abs;
        this.loadedFiles.add(abs);
        try (var xwpfDocument = new XWPFDocument(Files.newInputStream(abs))) {
            return evalDocument(xwpfDocument);
        } finally {
            this.currentFile = prev;
        }
    }

    public void importFile(String relativeOrAbs) throws IOException {
        Path target = Path.of(relativeOrAbs);
        if (!target.isAbsolute() && currentFile != null && currentFile.getParent() != null) {
            target = currentFile.getParent().resolve(target);
        }
        target = target.toAbsolutePath().normalize();
        if (!loadedFiles.add(target)) {
            return;
        }
        MeowContext topScope = this;
        while (topScope.parent != null && topScope.parent != ROOT) {
            topScope = topScope.parent;
        }
        Path prev = topScope.currentFile;
        topScope.currentFile = target;
        try (var doc = new XWPFDocument(Files.newInputStream(target))) {
            topScope.evalDocument(doc);
        } finally {
            topScope.currentFile = prev;
        }
    }

    public MeowValue evalDocument(XWPFDocument document) {
        MeowValue last = MeowUnit.UNIT;
        for (XWPFParagraph paragraph : document.getParagraphs()) {
            MeowExpression expr = MeowParser.parse(paragraph.getRuns(), true);
            log(">>> [{0}]", expr.toDebugString());
            last = expr.eval(this);
            log("|   >>> return {0} in {1}", last.toDebugString(this), this);
        }
        return last;
    }

    public void log(String pattern, Object... args) {
        if (Meow.DEBUG) {
            String msg = "[DEBUG] " + MessageFormat.format(pattern, args);
            if (terminal != null) {
                terminal.writer().println(msg);
            } else {
                System.out.println(msg);
            }
        }
    }

    @Override
    public String toString() {
        return "Context@" + Integer.toHexString(hashCode());
    }
}
