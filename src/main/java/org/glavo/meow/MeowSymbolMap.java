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

import org.glavo.meow.ast.MeowExpression;
import org.glavo.meow.stdlib.MeowStdlibRegistry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class MeowSymbolMap {

    public static final MeowSymbolMap INSTANCE = new MeowSymbolMap();
    static {
        for (MeowStdlibRegistry.Entry entry : MeowStdlibRegistry.allByName().values()) {
            INSTANCE.builtinSymbols.putIfAbsent(entry.meow(), "@" + entry.name());
        }
    }

    final Map<Meow, String> builtinSymbols = new LinkedHashMap<>();
    final Map<Meow, String> userSymbols = new LinkedHashMap<>();

    public String get(Meow meow) {
        String name = builtinSymbols.get(meow);
        if (name != null) {
            return name;
        }

        name = userSymbols.computeIfAbsent(meow, k -> "$" + userSymbols.size());
        return name;
    }

    public String toString(List<MeowExpression> nodes) {
        return nodes.stream().map(MeowExpression::toDebugString)
                .collect(Collectors.joining(", ", "[", "]"));
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Symbols:\n");

        int maxLength = Math.max(
                builtinSymbols.values().stream().mapToInt(String::length).max().orElse(0),
                userSymbols.values().stream().mapToInt(String::length).max().orElse(0)
        ) + 1;

        Stream.concat(builtinSymbols.entrySet().stream(), userSymbols.entrySet().stream())
                .forEach(entry -> {
                    builder.append("  ").append(entry.getValue());
                    builder.repeat(' ', maxLength - entry.getValue().length());
                    builder.append(": ").append(entry.getKey()).append('\n');
                });

        if (builder.charAt(builder.length() - 1) == '\n') {
            builder.setLength(builder.length() - 1);
        }

        return builder.toString();
    }
}
