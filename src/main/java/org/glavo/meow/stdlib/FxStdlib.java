// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.stdlib;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.glavo.meow.MeowContext;
import org.glavo.meow.value.*;
import org.glavo.monetfx.Brightness;
import org.glavo.monetfx.ColorRole;
import org.glavo.monetfx.ColorScheme;
import org.glavo.monetfx.ColorSpecVersion;
import org.glavo.monetfx.ColorStyle;
import org.glavo.monetfx.Contrast;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.glavo.meow.stdlib.CoreStdlib.*;
import static org.glavo.meow.stdlib.MeowStdlibRegistry.registerFn;

/**
 * Pure, general-purpose JavaFX standard library for MeowLang.
 * Contains zero HMCL or Minecraft-specific logic.
 */
public final class FxStdlib {
    private static final AtomicBoolean FX_STARTED = new AtomicBoolean(false);
    private static volatile Path activeCssTempFile = null;

    public static void ensureFxStarted(Runnable onReady) {
        if (FX_STARTED.compareAndSet(false, true)) {
            try {
                Platform.setImplicitExit(false);
                Platform.startup(onReady);
            } catch (IllegalStateException alreadyStarted) {
                Platform.runLater(onReady);
            }
        } else {
            Platform.runLater(onReady);
        }
    }

    public static void registerAll() {
        registerFn("fx-start", 0xA00001, (ctx, args) -> {
            MeowFunction fn = asFn(arg(args, 0));
            ensureFxStarted(() -> invokeFx(ctx, fn, List.of()));
            return MeowBoolValue.TRUE;
        });

        registerFn("fx-later", 0xA00002, (ctx, args) -> {
            MeowFunction fn = asFn(arg(args, 0));
            Platform.runLater(() -> invokeFx(ctx, fn, List.of()));
            return MeowUnit.UNIT;
        });

        registerFn("fx-stage", 0xA00003, (ctx, args) -> {
            String title = toStr(ctx, arg(args, 0));
            double w = toLong(ctx, arg(args, 1));
            double h = toLong(ctx, arg(args, 2));
            Stage stage = new Stage();
            if (args.size() >= 4 && args.get(3) != MeowUnit.UNIT) {
                if (args.get(3) instanceof MeowText t && "transparent".equalsIgnoreCase(t.text())) {
                    stage.initStyle(StageStyle.TRANSPARENT);
                } else if (MeowBoolValue.isTruthy(args.get(3))) {
                    stage.initStyle(StageStyle.TRANSPARENT);
                }
            }
            stage.setTitle(title);
            stage.setWidth(w);
            stage.setHeight(h);
            stage.setMinWidth(Math.min(w, 800));
            stage.setMinHeight(Math.min(h, 480));
            return new MeowObject("fx-stage", stage);
        });

        registerFn("fx-scene", 0xA00004, (ctx, args) -> {
            Stage stage = asFx(arg(args, 0), Stage.class);
            Parent root = asFx(arg(args, 1), Parent.class);
            double w = toLong(ctx, arg(args, 2));
            double h = toLong(ctx, arg(args, 3));
            Scene scene = new Scene(root, w, h);
            if (stage.getStyle() == StageStyle.TRANSPARENT) {
                scene.setFill(Color.TRANSPARENT);
            }
            if (args.size() >= 5 && args.get(4) != MeowUnit.UNIT) {
                applyCssText(scene, toStr(ctx, args.get(4)));
            }
            stage.setScene(scene);
            return new MeowObject("fx-scene", scene);
        });

        registerFn("fx-set-css!", 0xA00005, (ctx, args) -> {
            Object h = asFx(arg(args, 0), Object.class);
            Scene scene = (h instanceof Stage st) ? st.getScene() : (Scene) h;
            if (scene != null) {
                applyCssText(scene, toStr(ctx, arg(args, 1)));
            }
            return MeowBoolValue.TRUE;
        });

        registerFn("fx-show", 0xA00006, (ctx, args) -> {
            Stage st = asFx(arg(args, 0), Stage.class);
            st.centerOnScreen();
            st.show();
            st.toFront();
            return MeowUnit.UNIT;
        });

        registerFn("fx-hide", 0xA00007, (ctx, args) -> {
            Object obj = asFx(arg(args, 0), Object.class);
            if (obj instanceof Stage st) st.hide();
            else if (obj instanceof Popup pop) pop.hide();
            return MeowUnit.UNIT;
        });

        registerFn("fx-close", 0xA00008, (ctx, args) -> {
            asFx(arg(args, 0), Stage.class).close();
            return MeowUnit.UNIT;
        });

        registerFn("fx-win-action", 0xA00009, (ctx, args) -> {
            Stage stage = asFx(arg(args, 0), Stage.class);
            String action = toStr(ctx, arg(args, 1)).toLowerCase();
            switch (action) {
                case "minimize" -> stage.setIconified(true);
                case "maximize" -> stage.setMaximized(!stage.isMaximized());
                case "close" -> {
                    stage.close();
                    Platform.exit();
                    System.exit(0);
                }
                case "icon" -> {
                    Path p = Path.of(toStr(ctx, arg(args, 2)));
                    if (Files.isRegularFile(p)) {
                        stage.getIcons().setAll(new Image(p.toUri().toString()));
                    }
                }
                case "drag" -> {
                    Node handle = asFx(arg(args, 2), Node.class);
                    final double[] offset = new double[2];
                    handle.setOnMousePressed(e -> {
                        if (e.getButton() == MouseButton.PRIMARY) {
                            offset[0] = e.getScreenX() - stage.getX();
                            offset[1] = e.getScreenY() - stage.getY();
                        }
                    });
                    handle.setOnMouseDragged(e -> {
                        if (e.getButton() == MouseButton.PRIMARY && !stage.isMaximized()) {
                            stage.setX(e.getScreenX() - offset[0]);
                            stage.setY(e.getScreenY() - offset[1]);
                        }
                    });
                    handle.setOnMouseClicked(e -> {
                        if (e.getClickCount() == 2 && e.getButton() == MouseButton.PRIMARY) {
                            stage.setMaximized(!stage.isMaximized());
                        }
                    });
                }
                case "resizable" -> {
                    Node root = stage.getScene() != null ? stage.getScene().getRoot() : null;
                    if (root != null) installUndecoratedResize(stage, root);
                }
                default -> {}
            }
            return MeowUnit.UNIT;
        });

        // Containers
        registerFn("fx-vbox", 0xA00010, (ctx, args) -> {
            VBox box = new VBox(args.isEmpty() ? 0 : toLong(ctx, args.get(0)));
            if (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) addClasses(box, toStr(ctx, args.get(1)));
            return new MeowObject("fx-node", box);
        });
        registerFn("fx-hbox", 0xA00011, (ctx, args) -> {
            HBox box = new HBox(args.isEmpty() ? 0 : toLong(ctx, args.get(0)));
            if (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) addClasses(box, toStr(ctx, args.get(1)));
            return new MeowObject("fx-node", box);
        });
        registerFn("fx-border-pane", 0xA00012, (ctx, args) -> {
            BorderPane bp = new BorderPane();
            if (!args.isEmpty() && args.get(0) != MeowUnit.UNIT) addClasses(bp, toStr(ctx, args.get(0)));
            return new MeowObject("fx-node", bp);
        });
        registerFn("fx-stack-pane", 0xA00013, (ctx, args) -> {
            StackPane sp = new StackPane();
            if (!args.isEmpty() && args.get(0) != MeowUnit.UNIT) addClasses(sp, toStr(ctx, args.get(0)));
            return new MeowObject("fx-node", sp);
        });
        registerFn("fx-flow-pane", 0xA00014, (ctx, args) -> {
            double hgap = args.size() >= 1 ? toLong(ctx, args.get(0)) : 8;
            double vgap = args.size() >= 2 ? toLong(ctx, args.get(1)) : hgap;
            FlowPane fp = new FlowPane(hgap, vgap);
            return new MeowObject("fx-node", fp);
        });
        registerFn("fx-scroll", 0xA00015, (ctx, args) -> {
            ScrollPane sp = new ScrollPane();
            sp.setFitToWidth(true);
            sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            sp.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
            if (!args.isEmpty() && args.get(0) != MeowUnit.UNIT) {
                sp.setContent(asFx(args.get(0), Node.class));
            }
            return new MeowObject("fx-node", sp);
        });
        registerFn("fx-spacer", 0xA00016, (ctx, args) -> {
            Region r = new Region();
            if (args.isEmpty()) {
                HBox.setHgrow(r, Priority.ALWAYS);
                VBox.setVgrow(r, Priority.ALWAYS);
            } else {
                double w = toLong(ctx, args.get(0));
                double h = args.size() >= 2 ? toLong(ctx, args.get(1)) : w;
                r.setMinSize(w, h);
                r.setPrefSize(w, h);
            }
            return new MeowObject("fx-node", r);
        });
        registerFn("fx-separator", 0xA00017, (ctx, args) -> new MeowObject("fx-node", new Separator()));

        // Controls
        registerFn("fx-label", 0xA00020, (ctx, args) -> {
            Label l = new Label(args.isEmpty() ? "" : toStr(ctx, args.get(0)));
            if (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) addClasses(l, toStr(ctx, args.get(1)));
            return new MeowObject("fx-node", l);
        });
        registerFn("fx-button", 0xA00021, (ctx, args) -> {
            Button b = new Button(args.isEmpty() ? "" : toStr(ctx, args.get(0)));
            if (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) {
                b.setOnAction(e -> invokeFx(ctx, fn, List.of()));
            }
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) addClasses(b, toStr(ctx, args.get(2)));
            return new MeowObject("fx-node", b);
        });
        registerFn("fx-svg", 0xA00022, (ctx, args) -> {
            String raw = toStr(ctx, arg(args, 0));
            String pathData = (raw.isEmpty() || raw.startsWith("M24 24Z")) ? raw : ("M24 24ZM0 0Z" + raw);
            double size = args.size() >= 2 ? toLong(ctx, args.get(1)) : 20;
            String color = (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) ? toStr(ctx, args.get(2)) : null;
            SVGPath svg = new SVGPath();
            svg.setContent(pathData);
            svg.getStyleClass().add("svg");
            if (color != null && !color.isEmpty()) svg.setStyle("-fx-fill: " + color + ";");
            StackPane wrap = new StackPane(svg);
            wrap.setMinSize(size, size);
            wrap.setPrefSize(size, size);
            wrap.setMaxSize(size, size);
            double scale = size / 24.0;
            svg.setScaleX(scale);
            svg.setScaleY(scale);
            wrap.setPickOnBounds(false);
            wrap.setMouseTransparent(true);
            return new MeowObject("fx-node", wrap);
        });
        registerFn("fx-image", 0xA00023, (ctx, args) -> {
            String src = toStr(ctx, arg(args, 0));
            double w = toLong(ctx, arg(args, 1));
            double h = toLong(ctx, arg(args, 2));
            boolean smooth = args.size() < 4 || MeowBoolValue.isTruthy(args.get(3));
            ImageView iv = new ImageView();
            iv.setFitWidth(w);
            iv.setFitHeight(h);
            iv.setPreserveRatio(true);
            iv.setSmooth(smooth);
            loadImageInto(iv, src);
            return new MeowObject("fx-node", iv);
        });
        registerFn("fx-bg-image!", 0xA00024, (ctx, args) -> {
            Region r = asFx(arg(args, 0), Region.class);
            MeowValue pathVal = arg(args, 1);
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) {
                r.setOpacity(Math.max(0.0, Math.min(1.0, toLong(ctx, args.get(2)) / 100.0)));
            }
            if (pathVal == MeowUnit.UNIT || toStr(ctx, pathVal).isEmpty()) {
                r.setBackground(null);
            } else {
                String src = toStr(ctx, pathVal);
                if (src.startsWith("#")) {
                    r.setBackground(new Background(new BackgroundFill(Color.web(src), CornerRadii.EMPTY, Insets.EMPTY)));
                } else {
                    String uri = src.startsWith("http://") || src.startsWith("https://") || src.startsWith("file:")
                            ? src : Path.of(src).toUri().toString();
                    Image img = new Image(uri, false);
                    BackgroundSize bsize = new BackgroundSize(BackgroundSize.AUTO, BackgroundSize.AUTO, false, false, false, true);
                    BackgroundImage bi = new BackgroundImage(img, BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER, bsize);
                    r.setBackground(new Background(bi));
                }
            }
            return arg(args, 0);
        });
        registerFn("fx-textfield", 0xA00025, (ctx, args) -> {
            TextField tf = new TextField(args.isEmpty() ? "" : toStr(ctx, args.get(0)));
            if (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) tf.setPromptText(toStr(ctx, args.get(1)));
            tf.getStyleClass().add("hmcl-input");
            return new MeowObject("fx-node", tf);
        });
        registerFn("fx-passwordfield", 0xA00026, (ctx, args) -> {
            PasswordField pf = new PasswordField();
            if (!args.isEmpty() && args.get(0) != MeowUnit.UNIT) pf.setPromptText(toStr(ctx, args.get(0)));
            pf.getStyleClass().add("hmcl-input");
            return new MeowObject("fx-node", pf);
        });
        registerFn("fx-textarea", 0xA00027, (ctx, args) -> {
            TextArea ta = new TextArea();
            ta.setEditable(args.isEmpty() || MeowBoolValue.isTruthy(args.get(0)));
            ta.setWrapText(true);
            return new MeowObject("fx-node", ta);
        });
        registerFn("fx-checkbox", 0xA00028, (ctx, args) -> {
            CheckBox cb = new CheckBox(toStr(ctx, arg(args, 0)));
            cb.setSelected(args.size() >= 2 && MeowBoolValue.isTruthy(args.get(1)));
            if (args.size() >= 3 && args.get(2) instanceof MeowFunction fn) {
                cb.selectedProperty().addListener((o, ov, nv) -> invokeFx(ctx, fn, List.of(MeowBoolValue.of(nv))));
            }
            return new MeowObject("fx-node", cb);
        });
        registerFn("fx-toggle", 0xA00029, (ctx, args) -> {
            boolean init = !args.isEmpty() && MeowBoolValue.isTruthy(args.get(0));
            MeowFunction onChange = (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) ? fn : null;
            ToggleButton tb = createMaterialToggle(ctx, init, onChange);
            return new MeowObject("fx-node", tb);
        });
        registerFn("fx-slider", 0xA0002A, (ctx, args) -> {
            double min = toLong(ctx, arg(args, 0));
            double max = toLong(ctx, arg(args, 1));
            double val = toLong(ctx, arg(args, 2));
            Slider sl = new Slider(min, max, val);
            sl.setBlockIncrement(128);
            if (args.size() >= 4 && args.get(3) instanceof MeowFunction fn) {
                sl.valueProperty().addListener((o, ov, nv) -> invokeFx(ctx, fn, List.of(new MeowIntegerValue(Math.round(nv.doubleValue())))));
            }
            return new MeowObject("fx-node", sl);
        });
        registerFn("fx-combo", 0xA0002B, (ctx, args) -> {
            ComboBox<String> cb = new ComboBox<>();
            cb.getStyleClass().add("hmcl-combo");
            if (!args.isEmpty() && args.get(0) instanceof MeowList list) {
                List<String> items = new ArrayList<>();
                for (MeowValue v : list.values()) items.add(toStr(ctx, v));
                cb.setItems(FXCollections.observableArrayList(items));
            }
            AtomicBoolean updating = new AtomicBoolean(false);
            cb.getProperties().put("meow.updating", updating);
            if (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) {
                cb.valueProperty().addListener((o, ov, nv) -> {
                    if (!updating.get() && nv != null) invokeFx(ctx, fn, List.of(MeowText.of(nv)));
                });
            }
            return new MeowObject("fx-node", cb);
        });
        registerFn("fx-progress", 0xA0002C, (ctx, args) -> {
            double v = args.isEmpty() ? 0.0 : (toLong(ctx, args.get(0)) / 100.0);
            ProgressBar pb = new ProgressBar(v);
            pb.setMaxWidth(Double.MAX_VALUE);
            return new MeowObject("fx-node", pb);
        });

        // Stacked multi-segment status bar (e.g. HMCL MemoryStatusBar)
        registerFn("fx-bar-multi", 0xA0002D, (ctx, args) -> {
            double pct1 = Math.max(0, Math.min(100, toLong(ctx, arg(args, 0)))) / 100.0;
            double pct2 = Math.max(0, Math.min(100, toLong(ctx, arg(args, 1)))) / 100.0;
            String c1 = toStr(ctx, arg(args, 2));
            String c2 = toStr(ctx, arg(args, 3));
            String track = toStr(ctx, arg(args, 4));
            double h = args.size() >= 6 ? toLong(ctx, args.get(5)) : 8;
            Pane p = new Pane();
            p.setMinHeight(h);
            p.setPrefHeight(h);
            p.setMaxHeight(h);
            p.setMaxWidth(Double.MAX_VALUE);
            p.setStyle("-fx-background-color: " + track + "; -fx-background-radius: 4;");
            Rectangle r2 = new Rectangle();
            r2.setArcWidth(6); r2.setArcHeight(6);
            r2.setFill(Color.web(c2));
            r2.setHeight(h);
            r2.widthProperty().bind(p.widthProperty().multiply(Math.min(1.0, pct1 + pct2)));
            Rectangle r1 = new Rectangle();
            r1.setArcWidth(6); r1.setArcHeight(6);
            r1.setFill(Color.web(c1));
            r1.setHeight(h);
            r1.widthProperty().bind(p.widthProperty().multiply(pct1));
            p.getChildren().addAll(r2, r1);
            return new MeowObject("fx-node", p);
        });

        // Generic TreeView (e.g. NBT Tree Editor)
        registerFn("fx-tree", 0xA0002E, (ctx, args) -> {
            MeowMap rootSpec = asMap(arg(args, 0));
            TreeItem<String> rootItem = buildTreeItem(ctx, rootSpec);
            rootItem.setExpanded(true);
            TreeView<String> tv = new TreeView<>(rootItem);
            tv.setShowRoot(true);
            return new MeowObject("fx-node", tv);
        });

        // Context / Popup Menu
        registerFn("fx-popup", 0xA0002F, (ctx, args) -> {
            Node anchor = asFx(arg(args, 0), Node.class);
            MeowList items = asList(arg(args, 1));
            MeowFunction onPick = asFn(arg(args, 2));
            boolean above = args.size() >= 4 && MeowBoolValue.isTruthy(args.get(3));
            ContextMenu cm = new ContextMenu();
            for (MeowValue v : items.values()) {
                String txt = toStr(ctx, v);
                if ("---".equals(txt)) {
                    cm.getItems().add(new SeparatorMenuItem());
                } else {
                    MenuItem mi = new MenuItem(txt);
                    mi.setOnAction(e -> invokeFx(ctx, onPick, List.of(MeowText.of(txt))));
                    cm.getItems().add(mi);
                }
            }
            cm.show(anchor, above ? Side.TOP : Side.BOTTOM, 0, above ? -4 : 4);
            return MeowUnit.UNIT;
        });

        // Manipulation
        registerFn("fx-add", 0xA00030, (ctx, args) -> {
            Object parent = asFx(arg(args, 0), Object.class);
            Node child = asFx(arg(args, 1), Node.class);
            String pos = (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) ? toStr(ctx, args.get(2)).toLowerCase() : "";
            if (parent instanceof BorderPane bp) {
                switch (pos) {
                    case "top", "north" -> bp.setTop(child);
                    case "bottom", "south" -> bp.setBottom(child);
                    case "left", "west" -> bp.setLeft(child);
                    case "right", "east" -> bp.setRight(child);
                    default -> bp.setCenter(child);
                }
            } else if (parent instanceof ScrollPane sp) {
                sp.setContent(child);
            } else if (parent instanceof Pane pane) {
                pane.getChildren().add(child);
                if ("grow".equals(pos)) {
                    HBox.setHgrow(child, Priority.ALWAYS);
                    VBox.setVgrow(child, Priority.ALWAYS);
                } else if (parent instanceof StackPane && !pos.isEmpty()) {
                    StackPane.setAlignment(child, parsePos(pos));
                }
            }
            return arg(args, 1);
        });

        registerFn("fx-clear", 0xA00031, (ctx, args) -> {
            Object p = asFx(arg(args, 0), Object.class);
            if (p instanceof Pane pane) pane.getChildren().clear();
            return arg(args, 0);
        });

        registerFn("fx-transition-set!", 0xA00032, (ctx, args) -> {
            StackPane container = asFx(arg(args, 0), StackPane.class);
            Node next = asFx(arg(args, 1), Node.class);
            String anim = args.size() >= 3 ? toStr(ctx, args.get(2)).toLowerCase() : "fade";
            container.getChildren().setAll(next);
            if ("none".equals(anim)) return arg(args, 1);
            next.setOpacity(0.0);
            FadeTransition ft = new FadeTransition(Duration.millis(170), next);
            ft.setFromValue(0.0);
            ft.setToValue(1.0);
            if ("slide".equals(anim)) {
                next.setTranslateY(12);
                TranslateTransition tt = new TranslateTransition(Duration.millis(170), next);
                tt.setFromY(12);
                tt.setToY(0);
                new ParallelTransition(ft, tt).play();
            } else {
                ft.play();
            }
            return arg(args, 1);
        });

        registerFn("fx-set!", 0xA00033, (ctx, args) -> {
            Object obj = asFx(arg(args, 0), Object.class);
            String prop = toStr(ctx, arg(args, 1)).toLowerCase();
            MeowValue val = arg(args, 2);
            switch (prop) {
                case "text" -> {
                    String s = toStr(ctx, val);
                    if (obj instanceof Labeled l) l.setText(s);
                    else if (obj instanceof TextInputControl t) t.setText(s);
                    else if (obj instanceof Stage st) st.setTitle(s);
                }
                case "append" -> {
                    if (obj instanceof TextArea ta) {
                        ta.appendText(toStr(ctx, val));
                    }
                }
                case "graphic" -> {
                    if (obj instanceof Labeled l) {
                        l.setGraphic(val == MeowUnit.UNIT ? null : asFx(val, Node.class));
                    }
                }
                case "graphic-gap" -> {
                    if (obj instanceof Labeled l) l.setGraphicTextGap(toLong(ctx, val));
                }
                case "image" -> {
                    if (obj instanceof ImageView iv) loadImageInto(iv, toStr(ctx, val));
                }
                case "style" -> {
                    if (obj instanceof Node n) n.setStyle(toStr(ctx, val));
                }
                case "style-class" -> {
                    if (obj instanceof Node n) {
                        n.getStyleClass().clear();
                        addClasses(n, toStr(ctx, val));
                    }
                }
                case "padding" -> {
                    if (obj instanceof Region r) r.setPadding(parseInsets(toStr(ctx, val)));
                }
                case "margin" -> {
                    if (obj instanceof Node n) {
                        Insets ins = parseInsets(toStr(ctx, val));
                        StackPane.setMargin(n, ins);
                        HBox.setMargin(n, ins);
                        VBox.setMargin(n, ins);
                        BorderPane.setMargin(n, ins);
                    }
                }
                case "align" -> {
                    Pos p = parsePos(toStr(ctx, val));
                    if (obj instanceof VBox b) b.setAlignment(p);
                    else if (obj instanceof HBox b) b.setAlignment(p);
                    else if (obj instanceof StackPane b) b.setAlignment(p);
                    else if (obj instanceof Labeled l) l.setAlignment(p);
                }
                case "pref-w" -> { if (obj instanceof Region r) r.setPrefWidth(toLong(ctx, val)); }
                case "pref-h" -> { if (obj instanceof Region r) r.setPrefHeight(toLong(ctx, val)); }
                case "min-w" -> { if (obj instanceof Region r) r.setMinWidth(toLong(ctx, val)); }
                case "min-h" -> { if (obj instanceof Region r) r.setMinHeight(toLong(ctx, val)); }
                case "max-w" -> {
                    if (obj instanceof Region r) {
                        long v = toLong(ctx, val);
                        r.setMaxWidth(v < 0 ? Double.MAX_VALUE : v);
                    }
                }
                case "max-h" -> {
                    if (obj instanceof Region r) {
                        long v = toLong(ctx, val);
                        r.setMaxHeight(v < 0 ? Double.MAX_VALUE : v);
                    }
                }
                case "size" -> {
                    if (obj instanceof Region r) {
                        String[] ps = toStr(ctx, val).split(",");
                        double w = Double.parseDouble(ps[0].trim());
                        double h = Double.parseDouble(ps[1].trim());
                        r.setMinSize(w, h); r.setPrefSize(w, h); r.setMaxSize(w, h);
                    }
                }
                case "visible" -> {
                    boolean vis = MeowBoolValue.isTruthy(val);
                    if (obj instanceof Node n) { n.setVisible(vis); n.setManaged(vis); }
                }
                case "disabled" -> {
                    if (obj instanceof Node n) n.setDisable(MeowBoolValue.isTruthy(val));
                }
                case "wrap" -> {
                    if (obj instanceof Labeled l) l.setWrapText(MeowBoolValue.isTruthy(val));
                }
                case "tooltip" -> {
                    if (obj instanceof Control c) c.setTooltip(new Tooltip(toStr(ctx, val)));
                    else if (obj instanceof Node n) Tooltip.install(n, new Tooltip(toStr(ctx, val)));
                }
                case "progress" -> {
                    if (obj instanceof ProgressBar pb) {
                        long p = toLong(ctx, val);
                        pb.setProgress(p < 0 ? ProgressBar.INDETERMINATE_PROGRESS : p / 100.0);
                    }
                }
                case "value" -> {
                    if (obj instanceof Slider s) s.setValue(toLong(ctx, val));
                    else if (obj instanceof ComboBox<?> raw) {
                        @SuppressWarnings("unchecked")
                        ComboBox<String> cb = (ComboBox<String>) raw;
                        AtomicBoolean u = (AtomicBoolean) cb.getProperties().get("meow.updating");
                        if (u != null) u.set(true);
                        try { cb.setValue(toStr(ctx, val)); } finally { if (u != null) u.set(false); }
                    }
                }
                case "items" -> {
                    if (obj instanceof ComboBox<?> raw) {
                        @SuppressWarnings("unchecked")
                        ComboBox<String> cb = (ComboBox<String>) raw;
                        AtomicBoolean u = (AtomicBoolean) cb.getProperties().get("meow.updating");
                        if (u != null) u.set(true);
                        try {
                            List<String> items = new ArrayList<>();
                            for (MeowValue v : asList(val).values()) items.add(toStr(ctx, v));
                            cb.setItems(FXCollections.observableArrayList(items));
                        } finally {
                            if (u != null) u.set(false);
                        }
                    }
                }
                case "checked" -> {
                    boolean ch = MeowBoolValue.isTruthy(val);
                    if (obj instanceof CheckBox cb) cb.setSelected(ch);
                    else if (obj instanceof RadioButton rb) rb.setSelected(ch);
                    else if (obj instanceof ToggleButton tb) tb.setSelected(ch);
                }
                case "color" -> {
                    if (obj instanceof ColorPicker cp) {
                        try { cp.setValue(Color.web(toStr(ctx, val))); } catch (Exception ignored) {}
                    }
                }
                case "rotate" -> {
                    if (obj instanceof Node n) n.setRotate(toLong(ctx, val));
                }
                case "hgrow" -> {
                    if (obj instanceof Node n) HBox.setHgrow(n, MeowBoolValue.isTruthy(val) ? Priority.ALWAYS : Priority.NEVER);
                }
                case "vgrow" -> {
                    if (obj instanceof Node n) VBox.setVgrow(n, MeowBoolValue.isTruthy(val) ? Priority.ALWAYS : Priority.NEVER);
                }
                case "mouse-transparent" -> {
                    if (obj instanceof Node n) n.setMouseTransparent(MeowBoolValue.isTruthy(val));
                }
                case "fit-height" -> {
                    if (obj instanceof ScrollPane sp) sp.setFitToHeight(MeowBoolValue.isTruthy(val));
                }
                case "opacity" -> {
                    if (obj instanceof Node n) n.setOpacity(toLong(ctx, val) / 100.0);
                }
                case "svg-fill" -> {
                    if (obj instanceof StackPane sp && !sp.getChildren().isEmpty() && sp.getChildren().get(0) instanceof SVGPath svg) {
                        svg.setStyle("-fx-fill: " + toStr(ctx, val) + ";");
                    }
                }
                case "pick-on-bounds" -> {
                    if (obj instanceof Node n) n.setPickOnBounds(MeowBoolValue.isTruthy(val));
                }
                default -> {}
            }
            return arg(args, 0);
        });

        registerFn("fx-get", 0xA00034, (ctx, args) -> {
            Object obj = asFx(arg(args, 0), Object.class);
            String prop = toStr(ctx, arg(args, 1)).toLowerCase();
            return switch (prop) {
                case "text" -> {
                    if (obj instanceof TextInputControl t) yield MeowText.of(t.getText());
                    if (obj instanceof Labeled l) yield MeowText.of(l.getText());
                    yield MeowText.of("");
                }
                case "checked" -> {
                    if (obj instanceof CheckBox cb) yield MeowBoolValue.of(cb.isSelected());
                    if (obj instanceof ToggleButton tb) yield MeowBoolValue.of(tb.isSelected());
                    yield MeowBoolValue.FALSE;
                }
                case "value" -> {
                    if (obj instanceof Slider s) yield new MeowIntegerValue(Math.round(s.getValue()));
                    if (obj instanceof ComboBox<?> cb) {
                        Object v = cb.getValue();
                        yield v == null ? MeowUnit.UNIT : MeowText.of(v.toString());
                    }
                    yield MeowUnit.UNIT;
                }
                default -> MeowUnit.UNIT;
            };
        });

        registerFn("fx-style-add!", 0xA00035, (ctx, args) -> {
            Node n = asFx(arg(args, 0), Node.class);
            addClasses(n, toStr(ctx, arg(args, 1)));
            return arg(args, 0);
        });

        registerFn("fx-style-remove!", 0xA00036, (ctx, args) -> {
            Node n = asFx(arg(args, 0), Node.class);
            for (String cls : toStr(ctx, arg(args, 1)).split("\\s+")) {
                n.getStyleClass().remove(cls);
            }
            return arg(args, 0);
        });

        registerFn("fx-on", 0xA00037, (ctx, args) -> {
            Node n = asFx(arg(args, 0), Node.class);
            String ev = toStr(ctx, arg(args, 1)).toLowerCase();
            MeowFunction fn = asFn(arg(args, 2));
            switch (ev) {
                case "click" -> {
                    if (n instanceof ButtonBase b) b.setOnAction(e -> invokeFx(ctx, fn, List.of()));
                    else n.addEventHandler(MouseEvent.MOUSE_CLICKED, e -> {
                        if (e.getButton() == MouseButton.PRIMARY) {
                            invokeFx(ctx, fn, List.of());
                            e.consume();
                        }
                    });
                }
                case "right-click" -> n.addEventHandler(MouseEvent.MOUSE_CLICKED, e -> {
                    if (e.getButton() == MouseButton.SECONDARY) {
                        invokeFx(ctx, fn, List.of());
                        e.consume();
                    }
                });
                case "scroll" -> n.addEventHandler(ScrollEvent.SCROLL, e -> {
                    double dy = e.getDeltaY();
                    if (dy != 0) {
                        invokeFx(ctx, fn, List.of(new MeowIntegerValue(dy > 0 ? -1 : 1)));
                        e.consume();
                    }
                });
                case "enter" -> {
                    if (n instanceof TextField tf) tf.setOnAction(e -> invokeFx(ctx, fn, List.of(MeowText.of(tf.getText()))));
                }
                case "change" -> {
                    if (n instanceof TextInputControl t) t.textProperty().addListener((o, ov, nv) -> invokeFx(ctx, fn, List.of(MeowText.of(nv))));
                }
                default -> {}
            }
            return arg(args, 0);
        });

        registerFn("fx-on-drop", 0xA00038, (ctx, args) -> {
            Node target = asFx(arg(args, 0), Node.class);
            MeowFunction onFiles = asFn(arg(args, 1));
            target.setOnDragOver(e -> {
                if (e.getDragboard().hasFiles()) {
                    e.acceptTransferModes(TransferMode.COPY_OR_MOVE);
                }
                e.consume();
            });
            target.setOnDragDropped(e -> {
                Dragboard db = e.getDragboard();
                boolean ok = false;
                if (db.hasFiles()) {
                    List<MeowValue> paths = new ArrayList<>();
                    for (File f : db.getFiles()) paths.add(MeowText.of(f.getAbsolutePath()));
                    invokeFx(ctx, onFiles, List.of(new MeowList(paths)));
                    ok = true;
                }
                e.setDropCompleted(ok);
                e.consume();
            });
            return arg(args, 0);
        });

        registerFn("fx-choose-file", 0xA00039, (ctx, args) -> {
            Stage owner = args.get(0) == MeowUnit.UNIT ? null : asFx(args.get(0), Stage.class);
            FileChooser fc = new FileChooser();
            fc.setTitle(toStr(ctx, arg(args, 1)));
            File f = fc.showOpenDialog(owner);
            return f == null ? MeowUnit.UNIT : MeowText.of(f.getAbsolutePath());
        });

        registerFn("fx-choose-dir", 0xA0003A, (ctx, args) -> {
            Stage owner = args.get(0) == MeowUnit.UNIT ? null : asFx(args.get(0), Stage.class);
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle(toStr(ctx, arg(args, 1)));
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) {
                File init = new File(toStr(ctx, args.get(2)));
                if (init.isDirectory()) dc.setInitialDirectory(init);
            }
            File f = dc.showDialog(owner);
            return f == null ? MeowUnit.UNIT : MeowText.of(f.getAbsolutePath());
        });

        registerFn("fx-save-file", 0xA0003B, (ctx, args) -> {
            Stage owner = args.get(0) == MeowUnit.UNIT ? null : asFx(args.get(0), Stage.class);
            FileChooser fc = new FileChooser();
            fc.setTitle(toStr(ctx, arg(args, 1)));
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) fc.setInitialFileName(toStr(ctx, args.get(2)));
            File f = fc.showSaveDialog(owner);
            return f == null ? MeowUnit.UNIT : MeowText.of(f.getAbsolutePath());
        });

        registerFn("fx-snapshot", 0xA0003C, (ctx, args) -> {
            Stage st = asFx(arg(args, 0), Stage.class);
            Path dest = Path.of(toStr(ctx, arg(args, 1)));
            return MeowBoolValue.of(snapshotStage(st, dest));
        });

        // Material 3 MonetFX color scheme CSS generator (matches HMCL 3.18 StyleSheets.java 1:1)
        registerFn("fx-monet-css", 0xA00040, (ctx, args) -> {
            String seedHex = toStr(ctx, arg(args, 0));
            boolean dark = args.size() >= 2 && MeowBoolValue.isTruthy(args.get(1));
            String styleStr = args.size() >= 3 ? toStr(ctx, args.get(2)).toUpperCase() : "FIDELITY";
            return MeowText.of(generateMonetCss(seedHex, dark, styleStr));
        });

        // Material circular indeterminate spinner
        registerFn("fx-spinner", 0xA00041, (ctx, args) -> {
            double radius = args.isEmpty() ? 10 : toLong(ctx, args.get(0));
            Arc arc = new Arc(0, 0, radius, radius, 0, 260);
            arc.setType(ArcType.OPEN);
            arc.setFill(Color.TRANSPARENT);
            arc.setStrokeWidth(Math.max(2.0, radius * 0.22));
            arc.setStrokeLineCap(StrokeLineCap.ROUND);
            arc.getStyleClass().add("arc");
            StackPane sp = new StackPane(arc);
            sp.getStyleClass().add("jfx-spinner");
            double box = (radius + 3) * 2;
            sp.setMinSize(box, box);
            sp.setPrefSize(box, box);
            sp.setMaxSize(box, box);
            RotateTransition rt = new RotateTransition(Duration.millis(900), arc);
            rt.setByAngle(360);
            rt.setCycleCount(Animation.INDEFINITE);
            rt.setInterpolator(Interpolator.LINEAR);
            rt.play();
            return new MeowObject("fx-node", sp);
        });

        // Material 3 RadioButton
        registerFn("fx-radio", 0xA00042, (ctx, args) -> {
            boolean sel = !args.isEmpty() && MeowBoolValue.isTruthy(args.get(0));
            String text = (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) ? toStr(ctx, args.get(1)) : "";
            RadioButton rb = new RadioButton(text);
            rb.getStyleClass().add("jfx-radio-button");
            rb.setSelected(sel);
            if (args.size() >= 3 && args.get(2) instanceof MeowFunction fn) {
                rb.setOnAction(e -> invokeFx(ctx, fn, List.of(MeowBoolValue.of(rb.isSelected()))));
            }
            return new MeowObject("fx-node", rb);
        });

        // JavaFX ColorPicker with HMCL standard palette
        registerFn("fx-color-picker", 0xA00043, (ctx, args) -> {
            String hex = args.isEmpty() ? "#5C6BC0" : toStr(ctx, args.get(0));
            ColorPicker cp = new ColorPicker(Color.web(hex));
            cp.getStyleClass().add("jfx-color-picker");
            cp.getCustomColors().setAll(
                    Color.web("#5C6BC0"), Color.web("#283593"), Color.web("#43A047"),
                    Color.web("#E67E22"), Color.web("#9C27B0"), Color.web("#B71C1C"));
            if (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) {
                cp.setOnAction(e -> {
                    Color c = cp.getValue();
                    if (c != null) invokeFx(ctx, fn, List.of(MeowText.of(colorHex(c))));
                });
            }
            return new MeowObject("fx-node", cp);
        });

        // Rounded clip matching HMCL 3.18 MainWindowPane (ARC = 8.0)
        registerFn("fx-clip-round!", 0xA00044, (ctx, args) -> {
            Region r = asFx(arg(args, 0), Region.class);
            double arc = args.size() >= 2 ? toLong(ctx, args.get(1)) : 8.0;
            Rectangle clip = new Rectangle();
            clip.setArcWidth(arc);
            clip.setArcHeight(arc);
            clip.widthProperty().bind(r.widthProperty());
            clip.heightProperty().bind(r.heightProperty());
            r.setClip(clip);
            return arg(args, 0);
        });

        // Floating custom Popup hosting any JavaFX Node (HMCL 3.18 PopupMenu / LineSelectButton)
        registerFn("fx-popup-node", 0xA00045, (ctx, args) -> {
            Node anchor = asFx(arg(args, 0), Node.class);
            Node content = asFx(arg(args, 1), Node.class);
            boolean above = args.size() >= 3 && MeowBoolValue.isTruthy(args.get(2));
            boolean alignRight = args.size() >= 4 && MeowBoolValue.isTruthy(args.get(3));
            Popup pop = new Popup();
            pop.setAutoHide(true);
            pop.setAutoFix(true);
            pop.setHideOnEscape(true);
            StackPane wrap = new StackPane(content);
            wrap.getStyleClass().addAll("jfx-popup-container", "depth-2");
            if (anchor.getScene() != null) {
                wrap.getStylesheets().setAll(anchor.getScene().getStylesheets());
            }
            pop.getContent().add(wrap);
            Bounds b = anchor.localToScreen(anchor.getBoundsInLocal());
            if (b != null && anchor.getScene() != null && anchor.getScene().getWindow() != null) {
                double x = alignRight ? b.getMaxX() - 220 : b.getMinX();
                double y = above ? b.getMinY() - 10 : b.getMaxY() + 2;
                pop.show(anchor.getScene().getWindow(), x, y);
                if (above) {
                    Platform.runLater(() -> pop.setY(Math.max(8, b.getMinY() - pop.getHeight() - 2)));
                }
                if (alignRight) {
                    Platform.runLater(() -> pop.setX(Math.max(8, b.getMaxX() - pop.getWidth())));
                }
            }
            return new MeowObject("fx-popup", pop);
        });

        // Extract dominant Monet seed color from an image path
        registerFn("fx-extract-color", 0xA00046, (ctx, args) -> {
            String path = toStr(ctx, arg(args, 0));
            return MeowText.of(extractSeedColorHex(path));
        });
    }

    private static String generateMonetCss(String seedHex, boolean dark, String styleStr) {
        Color seed;
        try { seed = Color.web(seedHex); } catch (Exception e) { seed = Color.web("#5C6BC0"); }
        ColorStyle style;
        try { style = ColorStyle.valueOf(styleStr); } catch (Exception e) { style = ColorStyle.FIDELITY; }
        ColorScheme scheme = ColorScheme.newBuilder()
                .setPrimaryColorSeed(seed)
                .setColorStyle(style)
                .setBrightness(dark ? Brightness.DARK : Brightness.LIGHT)
                .setSpecVersion(ColorSpecVersion.SPEC_2025)
                .setContrast(Contrast.DEFAULT)
                .build();
        StringBuilder sb = new StringBuilder("* {\n");
        for (ColorRole role : ColorRole.ALL) {
            sb.append("  ").append(role.getVariableName()).append(": ").append(colorHex(scheme.getColor(role))).append(";\n");
        }
        sb.append("  -monet-primary-seed: ").append(colorHex(scheme.getPrimaryColorSeed())).append(";\n");
        appendAlpha(sb, scheme, ColorRole.PRIMARY, 0.50);
        appendAlpha(sb, scheme, ColorRole.PRIMARY, 0.80);
        appendAlpha(sb, scheme, ColorRole.SECONDARY_CONTAINER, 0.50);
        appendAlpha(sb, scheme, ColorRole.SURFACE, 0.50);
        appendAlpha(sb, scheme, ColorRole.SURFACE, 0.80);
        appendAlpha(sb, scheme, ColorRole.ON_SURFACE_VARIANT, 0.38);
        appendAlpha(sb, scheme, ColorRole.SURFACE_CONTAINER_LOW, 0.80);
        appendAlpha(sb, scheme, ColorRole.SECONDARY_CONTAINER, 0.80);
        appendAlpha(sb, scheme, ColorRole.INVERSE_SURFACE, 0.80);
        sb.append("}\n");
        return sb.toString();
    }

    private static void appendAlpha(StringBuilder sb, ColorScheme scheme, ColorRole role, double alpha) {
        Color c = scheme.getColor(role);
        sb.append("  ").append(role.getVariableName()).append("-transparent-").append(String.format("%02d", (int) Math.round(alpha * 100)))
                .append(": ").append(String.format("#%02X%02X%02X%02X",
                        Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255),
                        Math.round(c.getBlue() * 255), Math.round(alpha * 255)))
                .append(";\n");
    }

    private static String colorHex(Color c) {
        return String.format("#%02X%02X%02X",
                Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    private static String extractSeedColorHex(String pathStr) {
        try {
            Path p = Path.of(pathStr);
            if (!Files.isRegularFile(p)) return "#5C6BC0";
            BufferedImage img = ImageIO.read(p.toFile());
            if (img == null) return "#5C6BC0";
            int w = img.getWidth(), h = img.getHeight();
            int stepX = Math.max(1, w / 32), stepY = Math.max(1, h / 32);
            double bestScore = -1;
            int bestRgb = 0x5C6BC0;
            for (int y = 0; y < h; y += stepY) {
                for (int x = 0; x < w; x += stepX) {
                    int rgb = img.getRGB(x, y);
                    Color c = Color.rgb((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
                    double sat = c.getSaturation(), bri = c.getBrightness();
                    double score = sat * (1.0 - Math.abs(bri - 0.55));
                    if (score > bestScore) { bestScore = score; bestRgb = rgb; }
                }
            }
            return String.format("#%02X%02X%02X", (bestRgb >> 16) & 0xFF, (bestRgb >> 8) & 0xFF, bestRgb & 0xFF);
        } catch (Exception e) {
            return "#5C6BC0";
        }
    }

    public static boolean snapshotStage(Stage st, Path dest) {
        if (st == null || st.getScene() == null) return false;
        try {
            WritableImage wi = st.getScene().snapshot(null);
            int w = (int) wi.getWidth();
            int h = (int) wi.getHeight();
            BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            PixelReader pr = wi.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    bi.setRGB(x, y, pr.getArgb(x, y));
                }
            }
            if (dest.getParent() != null) Files.createDirectories(dest.getParent());
            ImageIO.write(bi, "png", dest.toFile());
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static ToggleButton createMaterialToggle(MeowContext ctx, boolean init, MeowFunction onChange) {
        ToggleButton tb = new ToggleButton();
        tb.setSelected(init);
        tb.getStyleClass().setAll("jfx-switch");
        Pane artwork = new Pane();
        artwork.getStyleClass().add("switch-artwork");
        artwork.setPrefSize(40, 24);
        artwork.setMinSize(40, 24);
        artwork.setMaxSize(40, 24);
        Rectangle track = new Rectangle(40, 24);
        track.setArcWidth(24);
        track.setArcHeight(24);
        track.getStyleClass().add("switch-track");
        Circle handle = new Circle(7);
        handle.setCenterY(12);
        handle.getStyleClass().add("switch-handle");
        SVGPath checkIcon = new SVGPath();
        checkIcon.setContent("M24 24ZM0 0ZM9.55 18 3.85 12.3 5.275 10.875 9.55 15.15 18.725 5.975 20.15 7.4 9.55 18Z");
        checkIcon.getStyleClass().add("switch-icon");
        checkIcon.setScaleX(0.45);
        checkIcon.setScaleY(0.45);
        checkIcon.setLayoutX(16);
        checkIcon.setLayoutY(0);
        artwork.getChildren().addAll(track, handle, checkIcon);
        Runnable sync = () -> {
            boolean on = tb.isSelected();
            handle.setRadius(on ? 8.5 : 6.0);
            handle.setCenterX(on ? 28.0 : 12.0);
            checkIcon.setVisible(on);
        };
        sync.run();
        tb.selectedProperty().addListener((o, ov, nv) -> {
            sync.run();
            if (onChange != null) invokeFx(ctx, onChange, List.of(MeowBoolValue.of(nv)));
        });
        tb.setGraphic(artwork);
        return tb;
    }

    private static TreeItem<String> buildTreeItem(MeowContext ctx, MeowMap node) {
        String label = toStr(ctx, node.entries().getOrDefault("label", MeowText.of("")));
        TreeItem<String> item = new TreeItem<>(label);
        MeowValue iconVal = node.entries().get("icon");
        if (iconVal instanceof MeowText t && !t.text().isEmpty()) {
            Path p = Path.of(t.text());
            if (Files.isRegularFile(p)) {
                ImageView iv = new ImageView(new Image(p.toUri().toString()));
                iv.setFitWidth(16); iv.setFitHeight(16);
                item.setGraphic(iv);
            }
        }
        MeowValue childrenVal = node.entries().get("children");
        if (childrenVal instanceof MeowList list) {
            for (MeowValue c : list.values()) {
                if (c instanceof MeowMap cm) item.getChildren().add(buildTreeItem(ctx, cm));
            }
        }
        return item;
    }

    private static void loadImageInto(ImageView iv, String src) {
        if (src == null || src.isEmpty()) {
            iv.setImage(null);
            return;
        }
        try {
            if (src.startsWith("http://") || src.startsWith("https://")) {
                iv.setImage(new Image(src, true));
            } else {
                Path p = Path.of(src);
                if (Files.isRegularFile(p)) iv.setImage(new Image(p.toUri().toString()));
            }
        } catch (Exception ignored) {}
    }

    private static void applyCssText(Scene scene, String css) {
        try {
            Path tmp = Files.createTempFile("meow-fx-", ".css");
            tmp.toFile().deleteOnExit();
            Files.writeString(tmp, css, StandardCharsets.UTF_8);
            Path prev = activeCssTempFile;
            activeCssTempFile = tmp;
            scene.getStylesheets().setAll(tmp.toUri().toString());
            if (prev != null) {
                try { Files.deleteIfExists(prev); } catch (Exception ignored) {}
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void installUndecoratedResize(Stage stage, Node root) {
        final double[] start = new double[4];
        final int[] mode = {0}; // 1=right, 2=bottom, 3=corner
        root.setOnMouseMoved(e -> {
            double x = e.getSceneX(), y = e.getSceneY(), w = stage.getWidth(), h = stage.getHeight();
            boolean r = x >= w - 6, b = y >= h - 6;
            if (r && b) root.setCursor(javafx.scene.Cursor.SE_RESIZE);
            else if (r) root.setCursor(javafx.scene.Cursor.E_RESIZE);
            else if (b) root.setCursor(javafx.scene.Cursor.S_RESIZE);
            else root.setCursor(javafx.scene.Cursor.DEFAULT);
        });
        root.setOnMousePressed(e -> {
            double x = e.getSceneX(), y = e.getSceneY(), w = stage.getWidth(), h = stage.getHeight();
            boolean r = x >= w - 6, b = y >= h - 6;
            mode[0] = (r && b) ? 3 : (r ? 1 : (b ? 2 : 0));
            start[0] = e.getScreenX(); start[1] = e.getScreenY();
            start[2] = w; start[3] = h;
        });
        root.setOnMouseDragged(e -> {
            if (mode[0] == 0 || stage.isMaximized()) return;
            if (mode[0] == 1 || mode[0] == 3) {
                stage.setWidth(Math.max(stage.getMinWidth(), start[2] + (e.getScreenX() - start[0])));
            }
            if (mode[0] == 2 || mode[0] == 3) {
                stage.setHeight(Math.max(stage.getMinHeight(), start[3] + (e.getScreenY() - start[1])));
            }
        });
    }

    private static void addClasses(Node n, String clsStr) {
        for (String c : clsStr.trim().split("\\s+")) {
            if (!c.isEmpty() && !n.getStyleClass().contains(c)) n.getStyleClass().add(c);
        }
    }

    private static Insets parseInsets(String csv) {
        String[] p = csv.split(",");
        if (p.length == 1) { double a = Double.parseDouble(p[0].trim()); return new Insets(a); }
        if (p.length == 2) { double v = Double.parseDouble(p[0].trim()), h = Double.parseDouble(p[1].trim()); return new Insets(v, h, v, h); }
        return new Insets(Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()),
                Double.parseDouble(p[2].trim()), Double.parseDouble(p[3].trim()));
    }

    private static Pos parsePos(String s) {
        return switch (s.trim().toLowerCase()) {
            case "top-left" -> Pos.TOP_LEFT;
            case "top-center" -> Pos.TOP_CENTER;
            case "top-right" -> Pos.TOP_RIGHT;
            case "center-left", "left" -> Pos.CENTER_LEFT;
            case "center-right", "right" -> Pos.CENTER_RIGHT;
            case "bottom-left" -> Pos.BOTTOM_LEFT;
            case "bottom-center" -> Pos.BOTTOM_CENTER;
            case "bottom-right" -> Pos.BOTTOM_RIGHT;
            default -> Pos.CENTER;
        };
    }

    private static void invokeFx(MeowContext ctx, MeowFunction fn, List<MeowValue> args) {
        try {
            fn.applyValues(ctx, args);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private static <T> T asFx(MeowValue v, Class<T> type) {
        if (v instanceof MeowObject obj) return obj.as(type);
        throw new IllegalArgumentException("Expected JavaFX " + type.getSimpleName() + ", got " + v);
    }

    private FxStdlib() {}
}
