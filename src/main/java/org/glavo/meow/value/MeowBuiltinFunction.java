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
package org.glavo.meow.value;

import kala.ansi.AnsiString;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.glavo.meow.Meow;
import org.glavo.meow.MeowContext;
import org.glavo.meow.MeowUtils;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHighlightColor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

public enum MeowBuiltinFunction implements MeowFunction {
    PRINT("print", 0xEE0000) {
        @Override
        public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
            StringBuilder builder = new StringBuilder();

            boolean first = true;
            for (MeowValue value : args) {
                if (first) {
                    first = false;
                } else {
                    builder.append('\n');
                }

                if (value instanceof MeowText meowText && meowText.isRichText()) {
                    for (XWPFRun node : meowText.content()) {
                        String rawText = node.text();
                        if (rawText != null && !rawText.isEmpty()) {
                            var text = AnsiString.ofPlain(rawText);
                            if (node.isBold()) {
                                text = text.overlay(AnsiString.Bold.On);
                            }
                            if (node.getUnderline() != UnderlinePatterns.NONE) {
                                text = text.overlay(AnsiString.Underlined.On);
                            }
                            if (node.getColor() != null) {
                                int rgb = Meow.parseColor(node.getColor());
                                if (rgb != 0) {
                                    text = text.overlay(AnsiString.Color.True(rgb >> 16, (rgb >> 8) & 0xFF, rgb & 0xFF));
                                }
                            }
                            if (node.getTextHighlightColor() != STHighlightColor.NONE) {
                                AnsiString.Attribute backgroundColor = MeowUtils.attributeOf(node.getTextHighlightColor());
                                if (backgroundColor != null) {
                                    text = text.overlay(backgroundColor);
                                }
                            }

                            if (node.isItalic()) {
                                builder.append("\u001B[3m");
                            }

                            builder.append(text);

                            if (node.isItalic()) {
                                builder.append("\u001b[0m");
                            }
                        }

                        for (XWPFPicture picture : node.getEmbeddedPictures()) {
                            XWPFPictureData pictureData = picture.getPictureData();
                            byte[] data = pictureData.getData();
                            BufferedImage image;
                            try {
                                image = ImageIO.read(new ByteArrayInputStream(data));
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }

                            if (!builder.isEmpty() && builder.charAt(builder.length() - 1) != '\n') {
                                builder.append("\n");
                            }

                            for (int y = 0; y * 2 < image.getHeight(); y++) {
                                for (int x = 0; x < image.getWidth(); x++) {
                                    int topY = y * 2;
                                    int botY = Math.min(topY + 1, image.getHeight() - 1);
                                    MeowUtils.appendTrueRgbEscape(builder, false, image.getRGB(x, topY));
                                    MeowUtils.appendTrueRgbEscape(builder, true, image.getRGB(x, botY));
                                    builder.append('▀');
                                }
                                builder.append("\u001b[0m\n");
                            }
                        }
                    }
                } else {
                    builder.append(value.toDisplayString(context));
                }
            }

            if (context.getTerminal() != null) {
                context.getTerminal().writer().println(builder);
                context.getTerminal().flush();
            } else {
                System.out.println(builder);
            }
            return MeowUnit.UNIT;
        }
    },

    READLINE("readline", 0x00B0F0) {
        @Override
        public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
            String promptStr = null;
            if (args.size() == 1) {
                if (args.getFirst() instanceof MeowText prompt) {
                    promptStr = prompt.toDisplayString(context);
                } else {
                    throw new IllegalArgumentException("Expected a single text argument for prompt, but got: " + args.getFirst().toDisplayString(context));
                }
            } else if (args.size() > 1) {
                throw new IllegalArgumentException("Expected 0 or 1 arguments, but got: " + args.size());
            }

            String result;
            if (context.getReader() != null) {
                result = promptStr == null ? context.getReader().readLine() : context.getReader().readLine(promptStr);
            } else {
                if (promptStr != null) {
                    System.out.print(promptStr);
                    System.out.flush();
                }
                try {
                    java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, java.nio.charset.StandardCharsets.UTF_8));
                    result = br.readLine();
                    if (result == null) result = "";
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }

            return MeowText.of(result);
        }
    };

    private final String name;
    private final Meow meow;

    MeowBuiltinFunction(String name, int color) {
        this.name = name;
        this.meow = Meow.builtin(color, STHighlightColor.YELLOW);
    }

    @Override
    public String getName() {
        return name;
    }

    public Meow getMeow() {
        return meow;
    }

    @Override
    public abstract MeowValue applyValues(MeowContext context, List<MeowValue> args);
}
