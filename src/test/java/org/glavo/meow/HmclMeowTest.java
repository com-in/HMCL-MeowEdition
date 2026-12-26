// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow;

import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.glavo.meow.ast.MeowExpression;
import org.glavo.meow.stdlib.FxStdlib;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class HmclMeowTest {

    private static final List<String> HMCL_DOCX_MODULES = List.of(
            "main.docx", "config.docx", "svg_theme.docx", "auth.docx",
            "java_detect.docx", "minecraft.docx", "modloader.docx",
            "downloader.docx", "launcher.docx", "ui_widgets.docx",
            "ui_account_game.docx", "ui_instance.docx", "ui_download.docx",
            "ui_settings_tools.docx", "ui_decorator_root.docx"
    );

    @Test
    void testPureDocxSourceRequirement() throws Exception {
        // Ensure zero .meow plain-text source files exist anywhere in the repository
        try (Stream<Path> walk = Files.walk(Path.of("."))) {
            List<Path> forbidden = walk
                    .filter(p -> !p.toString().contains(".gradle") && !p.toString().contains("build"))
                    .filter(p -> p.toString().endsWith(".meow"))
                    .toList();
            assertTrue(forbidden.isEmpty(), "Repository must not contain .meow source files, found: " + forbidden);
        }

        // Verify all 15 HMCL .docx source files are valid OOXML documents containing executable MeowLang AST
        Path hmclDir = Path.of("hmcl");
        for (String mod : HMCL_DOCX_MODULES) {
            Path p = hmclDir.resolve(mod);
            assertTrue(Files.isRegularFile(p), "Missing .docx module: " + mod);
            int exprCount = 0;
            try (XWPFDocument doc = new XWPFDocument(Files.newInputStream(p))) {
                for (XWPFParagraph para : doc.getParagraphs()) {
                    MeowExpression expr = MeowParser.parse(para.getRuns(), true);
                    if (!"[]".equals(expr.toDebugString())) {
                        exprCount++;
                    }
                }
            }
            assertTrue(exprCount > 0, mod + " should contain parsed MeowLang expressions");
        }
    }

    @Test
    void testUpstreamHelloWorldCompatibility() throws Exception {
        Path demo = Path.of("demo", "HelloWorld.docx");
        assertTrue(Files.isRegularFile(demo), "demo/HelloWorld.docx should exist");
        PrintStream origOut = System.out;
        java.io.InputStream origIn = System.in;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream("Glavo\n".getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(baos, true, StandardCharsets.UTF_8));
            MeowContext ctx = new MeowContext(null, List.of());
            ctx.evalFile(demo);
        } finally {
            System.setOut(origOut);
            System.setIn(origIn);
        }
        String output = baos.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Glavo"), "HelloWorld.docx should greet input name: " + output);
    }

    @Test
    void testGplAdditionalTermsCompliance() throws Exception {
        // 1. Verbatim GNU GPLv3 + Additional Terms for Hello Minecraft! Launcher must be present
        Path licensePath = Path.of("LICENSE");
        assertTrue(Files.isRegularFile(licensePath), "Root LICENSE file must exist");
        String license = Files.readString(licensePath, StandardCharsets.UTF_8);
        assertTrue(license.contains("GNU GENERAL PUBLIC LICENSE"), "LICENSE must include GPLv3 text");
        assertTrue(license.contains("Additional Terms for Hello Minecraft! Launcher"),
                "LICENSE must preserve HMCL Additional Terms verbatim");
        assertTrue(license.contains("Under GPLv3, 7(c)."), "LICENSE must include Term 1 (7(c))");
        assertTrue(license.contains("Under GPLv3, 7(b)."), "LICENSE must include Term 2 (7(b))");

        Path noticePath = Path.of("NOTICE");
        assertTrue(Files.isRegularFile(noticePath), "NOTICE file with modification notice must exist");

        // 2. Every .docx module must carry SPDX GPL-3.0-or-later WITH AdditionRef-HMCL header
        Path hmclDir = Path.of("hmcl");
        for (String mod : HMCL_DOCX_MODULES) {
            String fullText = readDocxText(hmclDir.resolve(mod));
            assertTrue(fullText.contains("GPL-3.0-or-later WITH AdditionRef-HMCL"),
                    mod + " must carry SPDX GPLv3 + HMCL Additional Terms notice");
        }

        // 3. Term 1 (GPLv3 §7(c)): distinguished software name & version in config.docx
        String configAst = dumpDocxAst(hmclDir.resolve("config.docx"));
        assertTrue(configAst.contains("HMCL-Meow"), "config.docx must define distinguished name HMCL-Meow");
        assertTrue(configAst.contains("3.18.0-meow"), "config.docx must define distinguished version 3.18.0-meow");

        // 4. Term 2 (GPLv3 §7(b)): preserved HMCL copyright declaration, EULA, and GPLv3 open-source notice in About UI
        String settingsAst = dumpDocxAst(hmclDir.resolve("ui_settings_tools.docx"));
        assertTrue(settingsAst.contains("Copyright (C) 2013-2026 The HMCL Authors"),
                "AboutPage must preserve exact HMCL copyright declaration (GPLv3 §7(b))");
        assertTrue(settingsAst.contains("https://docs.hmcl.net/eula/hmcl.html"),
                "AboutPage must include HMCL EULA link");
        assertTrue(settingsAst.contains("GPL v3 (https://github.com/HMCL-dev/HMCL)"),
                "AboutPage must preserve HMCL open-source GPL v3 notice");
    }

    private static String readDocxText(Path docxPath) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (XWPFDocument doc = new XWPFDocument(Files.newInputStream(docxPath))) {
            for (XWPFParagraph para : doc.getParagraphs()) {
                sb.append(para.getText()).append('\n');
            }
        }
        return sb.toString();
    }

    private static String dumpDocxAst(Path docxPath) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (XWPFDocument doc = new XWPFDocument(Files.newInputStream(docxPath))) {
            for (XWPFParagraph para : doc.getParagraphs()) {
                MeowExpression expr = MeowParser.parse(para.getRuns(), true);
                sb.append(expr.toDebugString()).append('\n');
            }
        }
        return sb.toString();
    }

    @Test
    void testRealMainDocxHeadlessCheck() throws Exception {
        PrintStream origOut = System.out;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(baos, true, StandardCharsets.UTF_8));
            MeowContext ctx = new MeowContext(null, List.of("--headless-check"));
            ctx.evalFile(Path.of("hmcl", "main.docx"));
        } finally {
            System.setOut(origOut);
        }
        String out = baos.toString(StandardCharsets.UTF_8);
        assertTrue(out.contains("HMCL-Meow 3.18.0-meow"), "Should print distinguished HMCL-Meow banner: " + out);
        assertTrue(out.contains("Copyright (C) 2013-2026 The HMCL Authors"), "Should display HMCL copyright: " + out);
        assertTrue(out.contains("自检通过"), "Should pass headless self-check: " + out);
        assertFalse(out.contains("javas=0"), "Should detect at least 1 Java installation: " + out);
        assertTrue(Files.isRegularFile(Path.of("hmcl", "assets", "wallpapers", "2021-08-26.jpg")));
        assertTrue(Files.isRegularFile(Path.of("hmcl", "assets", "avatar-steve.png")));
    }

    @Test
    void testJavaFxGuiRendersCleanlyFromPureDocx() throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        MeowContext ctx = new MeowContext(null, List.of());
        ctx.evalFile(Path.of("hmcl", "main.docx"));

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        for (int i = 0; i < 50; i++) {
            CountDownLatch poll = new CountDownLatch(1);
            FxStdlib.ensureFxStarted(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof Stage st && st.isShowing() && st.getTitle() != null && st.getTitle().contains("HMCL-Meow 3.18.0-meow")) {
                        stageRef.set(st);
                        latch.countDown();
                        break;
                    }
                }
                poll.countDown();
            });
            poll.await(1, TimeUnit.SECONDS);
            if (latch.await(120, TimeUnit.MILLISECONDS)) break;
        }

        Stage stage = stageRef.get();
        assertNotNull(stage, "HMCL-Meow 3.18.0-meow JavaFX MainWindowPane Stage should be showing");
        assertTrue(stage.getWidth() >= 800);
        assertTrue(stage.getHeight() >= 480);

        Thread.sleep(500);
        CountDownLatch snapLatch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                FxStdlib.snapshotStage(stage, Path.of("build", "hmcl-meow-fx-preview.png"));
            } finally {
                stage.close();
                snapLatch.countDown();
            }
        });
        assertTrue(snapLatch.await(5, TimeUnit.SECONDS));
        assertTrue(Files.isRegularFile(Path.of("build", "hmcl-meow-fx-preview.png")));
    }
}
