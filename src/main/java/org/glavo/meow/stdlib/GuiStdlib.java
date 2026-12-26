// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.stdlib;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import org.glavo.meow.MeowContext;
import org.glavo.meow.value.*;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.glavo.meow.stdlib.CoreStdlib.*;
import static org.glavo.meow.stdlib.MeowStdlibRegistry.registerFn;

public final class GuiStdlib {

    private static final class BgImagePanel extends JPanel {
        private volatile BufferedImage image;
        private volatile Color fallbackBg = new Color(0xECEFF1);

        BgImagePanel(LayoutManager layout) {
            super(layout);
            setOpaque(true);
        }

        void setImagePath(String path) {
            if (path == null || path.isEmpty()) {
                this.image = null;
            } else {
                try {
                    Path p = Path.of(path);
                    this.image = Files.isRegularFile(p) ? ImageIO.read(p.toFile()) : null;
                } catch (Exception e) {
                    this.image = null;
                }
            }
            repaint();
        }

        void setFallbackBg(Color c) {
            this.fallbackBg = c;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setColor(fallbackBg);
                g2.fillRect(0, 0, getWidth(), getHeight());
                BufferedImage img = this.image;
                if (img != null && getWidth() > 0 && getHeight() > 0) {
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    double scale = Math.max((double) getWidth() / img.getWidth(), (double) getHeight() / img.getHeight());
                    int dw = (int) Math.ceil(img.getWidth() * scale);
                    int dh = (int) Math.ceil(img.getHeight() * scale);
                    int dx = (getWidth() - dw) / 2;
                    int dy = (getHeight() - dh) / 2;
                    g2.drawImage(img, dx, dy, dw, dh, null);
                }
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class RgbaPanel extends JPanel {
        private volatile Color fill;
        private volatile int arc;

        RgbaPanel(LayoutManager layout, Color fill, int arc) {
            super(layout);
            this.fill = fill;
            this.arc = arc;
            setOpaque(false);
        }

        void setRgba(Color c) {
            this.fill = c;
            repaint();
        }

        void setArc(int arc) {
            this.arc = arc;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                if (arc > 0) {
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                } else {
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    public static void registerAll() {
        registerFn("ui-init", 0x900001, (ctx, args) -> {
            String theme = args.isEmpty() ? "light" : toStr(ctx, args.get(0)).toLowerCase();
            try {
                UIManager.put("Button.arc", 6);
                UIManager.put("Component.arc", 6);
                UIManager.put("TextComponent.arc", 6);
                UIManager.put("ProgressBar.arc", 6);
                UIManager.put("ScrollBar.thumbArc", 999);
                UIManager.put("ScrollBar.width", 9);
                if ("dark".equals(theme)) {
                    FlatDarkLaf.setup();
                } else {
                    FlatLightLaf.setup();
                }
                Font defaultFont = pickUiFont(13, Font.PLAIN);
                UIManager.put("defaultFont", defaultFont);
            } catch (Throwable ignored) {}
            return MeowBoolValue.TRUE;
        });

        registerFn("ui-later", 0x900002, (ctx, args) -> {
            MeowFunction fn = asFn(arg(args, 0));
            SwingUtilities.invokeLater(() -> {
                try {
                    fn.applyValues(ctx, List.of());
                } catch (Throwable t) {
                    t.printStackTrace();
                }
            });
            return MeowUnit.UNIT;
        });

        registerFn("ui-frame", 0x900003, (ctx, args) -> {
            String title = toStr(ctx, arg(args, 0));
            int w = (int) toLong(ctx, arg(args, 1));
            int h = (int) toLong(ctx, arg(args, 2));
            JFrame frame = new JFrame(title);
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            frame.setSize(w, h);
            frame.setMinimumSize(new Dimension(Math.min(w, 800), Math.min(h, 480)));
            frame.setLayout(new BorderLayout());
            return new MeowObject("frame", frame);
        });

        registerFn("ui-show", 0x900004, (ctx, args) -> {
            JFrame frame = asObj(arg(args, 0), JFrame.class);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            return MeowUnit.UNIT;
        });

        registerFn("ui-panel", 0x900005, (ctx, args) -> {
            String layout = args.isEmpty() ? "border" : toStr(ctx, args.get(0)).toLowerCase();
            int gap1 = args.size() >= 2 ? (int) toLong(ctx, args.get(1)) : 0;
            int gap2 = args.size() >= 3 ? (int) toLong(ctx, args.get(2)) : gap1;
            JPanel panel = new JPanel();
            applyLayout(panel, layout, gap1, gap2);
            return new MeowObject("panel", panel);
        });

        registerFn("ui-add", 0x900006, (ctx, args) -> {
            Container parent = asContainer(arg(args, 0));
            Component child = asObj(arg(args, 1), Component.class);
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) {
                String constraint = toStr(ctx, args.get(2));
                Object resolved = switch (constraint.toLowerCase()) {
                    case "north", "top" -> BorderLayout.NORTH;
                    case "south", "bottom" -> BorderLayout.SOUTH;
                    case "east", "right" -> BorderLayout.EAST;
                    case "west", "left" -> BorderLayout.WEST;
                    case "center" -> BorderLayout.CENTER;
                    default -> constraint;
                };
                parent.add(child, resolved);
            } else {
                parent.add(child);
            }
            parent.revalidate();
            parent.repaint();
            return arg(args, 1);
        });

        registerFn("ui-card-show", 0x900007, (ctx, args) -> {
            JPanel panel = asObj(arg(args, 0), JPanel.class);
            String name = toStr(ctx, arg(args, 1));
            if (panel.getLayout() instanceof CardLayout cl) {
                cl.show(panel, name);
            }
            return MeowUnit.UNIT;
        });

        registerFn("ui-clear", 0x900008, (ctx, args) -> {
            Container c = asContainer(arg(args, 0));
            c.removeAll();
            c.revalidate();
            c.repaint();
            return MeowUnit.UNIT;
        });

        registerFn("ui-label", 0x900009, (ctx, args) -> {
            String text = args.isEmpty() ? "" : toStr(ctx, args.get(0));
            int size = args.size() >= 2 ? (int) toLong(ctx, args.get(1)) : 13;
            boolean bold = args.size() >= 3 && MeowBoolValue.isTruthy(args.get(2));
            JLabel label = new JLabel(text);
            label.setFont(pickUiFont(size, bold ? Font.BOLD : Font.PLAIN));
            return new MeowObject("label", label);
        });

        registerFn("ui-button", 0x90000A, (ctx, args) -> {
            String text = args.isEmpty() ? "" : toStr(ctx, args.get(0));
            JButton btn = new JButton(text);
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            if (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) {
                btn.addActionListener(e -> invokeCallback(ctx, fn, List.of()));
            }
            return new MeowObject("button", btn);
        });

        registerFn("ui-textfield", 0x90000B, (ctx, args) -> {
            String initial = args.isEmpty() ? "" : toStr(ctx, args.get(0));
            JTextField tf = new JTextField(initial);
            if (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) {
                tf.putClientProperty("JTextField.placeholderText", toStr(ctx, args.get(1)));
            }
            return new MeowObject("textfield", tf);
        });

        registerFn("ui-textarea", 0x90000C, (ctx, args) -> {
            boolean editable = args.isEmpty() || MeowBoolValue.isTruthy(args.get(0));
            JTextArea ta = new JTextArea();
            ta.setEditable(editable);
            ta.setLineWrap(true);
            ta.setWrapStyleWord(false);
            ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            return new MeowObject("textarea", ta);
        });

        registerFn("ui-checkbox", 0x90000D, (ctx, args) -> {
            String text = toStr(ctx, arg(args, 0));
            boolean checked = args.size() >= 2 && MeowBoolValue.isTruthy(args.get(1));
            JCheckBox cb = new JCheckBox(text, checked);
            cb.setOpaque(false);
            if (args.size() >= 3 && args.get(2) instanceof MeowFunction fn) {
                cb.addActionListener(e -> invokeCallback(ctx, fn, List.of(MeowBoolValue.of(cb.isSelected()))));
            }
            return new MeowObject("checkbox", cb);
        });

        registerFn("ui-combo", 0x90000E, (ctx, args) -> {
            DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
            if (!args.isEmpty() && args.get(0) instanceof MeowList list) {
                for (MeowValue v : list.values()) model.addElement(toStr(ctx, v));
            }
            JComboBox<String> combo = new JComboBox<>(model);
            AtomicBoolean updating = new AtomicBoolean(false);
            combo.putClientProperty("meow.updating", updating);
            if (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) {
                combo.addActionListener(e -> {
                    if (!updating.get()) {
                        Object sel = combo.getSelectedItem();
                        invokeCallback(ctx, fn, List.of(sel == null ? MeowUnit.UNIT : MeowText.of(sel.toString())));
                    }
                });
            }
            return new MeowObject("combo", combo);
        });

        registerFn("ui-list", 0x90000F, (ctx, args) -> {
            DefaultListModel<String> model = new DefaultListModel<>();
            if (!args.isEmpty() && args.get(0) instanceof MeowList list) {
                for (MeowValue v : list.values()) model.addElement(toStr(ctx, v));
            }
            JList<String> jlist = new JList<>(model);
            jlist.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            jlist.setFixedCellHeight(34);
            if (args.size() >= 2 && args.get(1) instanceof MeowFunction fn) {
                jlist.addListSelectionListener(e -> {
                    if (!e.getValueIsAdjusting()) {
                        String sel = jlist.getSelectedValue();
                        invokeCallback(ctx, fn, List.of(sel == null ? MeowUnit.UNIT : MeowText.of(sel), new MeowIntegerValue(jlist.getSelectedIndex())));
                    }
                });
            }
            return new MeowObject("jlist", jlist);
        });

        registerFn("ui-progress", 0x900010, (ctx, args) -> {
            int min = args.size() >= 1 ? (int) toLong(ctx, args.get(0)) : 0;
            int max = args.size() >= 2 ? (int) toLong(ctx, args.get(1)) : 100;
            JProgressBar bar = new JProgressBar(min, max);
            bar.setStringPainted(true);
            return new MeowObject("progress", bar);
        });

        registerFn("ui-scroll", 0x900011, (ctx, args) -> {
            Component c = asObj(arg(args, 0), Component.class);
            JScrollPane sp = new JScrollPane(c);
            sp.setBorder(BorderFactory.createEmptyBorder());
            sp.getViewport().setOpaque(false);
            sp.setOpaque(false);
            sp.getVerticalScrollBar().setUnitIncrement(16);
            return new MeowObject("scroll", sp);
        });

        registerFn("ui-spacer", 0x900012, (ctx, args) -> {
            int w = args.size() >= 1 ? (int) toLong(ctx, args.get(0)) : 8;
            int h = args.size() >= 2 ? (int) toLong(ctx, args.get(1)) : 8;
            return new MeowObject("spacer", Box.createRigidArea(new Dimension(w, h)));
        });

        registerFn("ui-separator", 0x900013, (ctx, args) -> new MeowObject("separator", new JSeparator()));

        registerFn("ui-get", 0x900014, (ctx, args) -> {
            Object handle = asObj(arg(args, 0), Object.class);
            String prop = toStr(ctx, arg(args, 1)).toLowerCase();
            return switch (prop) {
                case "text" -> {
                    if (handle instanceof JTextComponent tc) yield MeowText.of(tc.getText());
                    if (handle instanceof JLabel l) yield MeowText.of(l.getText());
                    if (handle instanceof AbstractButton b) yield MeowText.of(b.getText());
                    yield MeowText.of("");
                }
                case "selected" -> {
                    if (handle instanceof JComboBox<?> cb) {
                        Object s = cb.getSelectedItem();
                        yield s == null ? MeowUnit.UNIT : MeowText.of(s.toString());
                    }
                    if (handle instanceof JList<?> jl) {
                        Object s = jl.getSelectedValue();
                        yield s == null ? MeowUnit.UNIT : MeowText.of(s.toString());
                    }
                    yield MeowUnit.UNIT;
                }
                case "selected-index" -> {
                    if (handle instanceof JComboBox<?> cb) yield new MeowIntegerValue(cb.getSelectedIndex());
                    if (handle instanceof JList<?> jl) yield new MeowIntegerValue(jl.getSelectedIndex());
                    yield new MeowIntegerValue(-1);
                }
                case "checked" -> {
                    if (handle instanceof AbstractButton b) yield MeowBoolValue.of(b.isSelected());
                    yield MeowBoolValue.FALSE;
                }
                case "value" -> {
                    if (handle instanceof JProgressBar pb) yield new MeowIntegerValue(pb.getValue());
                    yield new MeowIntegerValue(0);
                }
                default -> MeowUnit.UNIT;
            };
        });

        registerFn("ui-set!", 0x900015, (ctx, args) -> {
            Object handle = asObj(arg(args, 0), Object.class);
            String prop = toStr(ctx, arg(args, 1)).toLowerCase();
            MeowValue val = arg(args, 2);
            switch (prop) {
                case "text" -> {
                    String s = toStr(ctx, val);
                    if (handle instanceof JTextComponent tc) tc.setText(s);
                    else if (handle instanceof JLabel l) l.setText(s);
                    else if (handle instanceof AbstractButton b) b.setText(s);
                    else if (handle instanceof JProgressBar pb) pb.setString(s);
                    else if (handle instanceof JFrame f) f.setTitle(s);
                }
                case "append" -> {
                    if (handle instanceof JTextArea ta) {
                        ta.append(toStr(ctx, val));
                        ta.setCaretPosition(ta.getDocument().getLength());
                    }
                }
                case "items" -> {
                    MeowList list = asList(val);
                    if (handle instanceof JComboBox<?> raw) {
                        @SuppressWarnings("unchecked")
                        JComboBox<String> cb = (JComboBox<String>) raw;
                        AtomicBoolean updating = (AtomicBoolean) cb.getClientProperty("meow.updating");
                        if (updating != null) updating.set(true);
                        try {
                            DefaultComboBoxModel<String> m = new DefaultComboBoxModel<>();
                            for (MeowValue v : list.values()) m.addElement(toStr(ctx, v));
                            cb.setModel(m);
                        } finally {
                            if (updating != null) updating.set(false);
                        }
                    } else if (handle instanceof JList<?> raw) {
                        @SuppressWarnings("unchecked")
                        JList<String> jl = (JList<String>) raw;
                        DefaultListModel<String> m = new DefaultListModel<>();
                        for (MeowValue v : list.values()) m.addElement(toStr(ctx, v));
                        jl.setModel(m);
                    }
                }
                case "selected" -> {
                    String s = toStr(ctx, val);
                    if (handle instanceof JComboBox<?> cb) {
                        AtomicBoolean updating = (AtomicBoolean) cb.getClientProperty("meow.updating");
                        if (updating != null) updating.set(true);
                        try {
                            cb.setSelectedItem(s);
                        } finally {
                            if (updating != null) updating.set(false);
                        }
                    } else if (handle instanceof JList<?> jl) {
                        jl.setSelectedValue(s, true);
                    }
                }
                case "selected-index" -> {
                    int idx = (int) toLong(ctx, val);
                    if (handle instanceof JComboBox<?> cb && idx >= 0 && idx < cb.getItemCount()) cb.setSelectedIndex(idx);
                    else if (handle instanceof JList<?> jl && idx >= 0 && idx < jl.getModel().getSize()) jl.setSelectedIndex(idx);
                }
                case "checked" -> {
                    if (handle instanceof AbstractButton b) b.setSelected(MeowBoolValue.isTruthy(val));
                }
                case "value" -> {
                    if (handle instanceof JProgressBar pb) pb.setValue((int) toLong(ctx, val));
                }
                case "max" -> {
                    if (handle instanceof JProgressBar pb) pb.setMaximum((int) toLong(ctx, val));
                }
                case "indeterminate" -> {
                    if (handle instanceof JProgressBar pb) pb.setIndeterminate(MeowBoolValue.isTruthy(val));
                }
                case "enabled" -> {
                    if (handle instanceof Component c) c.setEnabled(MeowBoolValue.isTruthy(val));
                }
                case "visible" -> {
                    if (handle instanceof Component c) c.setVisible(MeowBoolValue.isTruthy(val));
                }
                case "opaque" -> {
                    boolean op = MeowBoolValue.isTruthy(val);
                    if (handle instanceof AbstractButton b) {
                        b.setOpaque(op);
                        b.setContentAreaFilled(op);
                    } else if (handle instanceof JComponent c) {
                        c.setOpaque(op);
                    }
                }
                case "bg" -> {
                    Color color = parseHexColor(toStr(ctx, val));
                    if (handle instanceof BgImagePanel bp) {
                        bp.setFallbackBg(color);
                    } else if (handle instanceof RgbaPanel rp) {
                        rp.setRgba(color);
                    } else if (handle instanceof JComponent c) {
                        c.setOpaque(true);
                        c.setBackground(color);
                    } else if (handle instanceof Component c) {
                        c.setBackground(color);
                    }
                }
                case "bg-image" -> {
                    if (handle instanceof BgImagePanel bp) {
                        bp.setImagePath(val == MeowUnit.UNIT ? "" : toStr(ctx, val));
                    }
                }
                case "rgba" -> {
                    if (handle instanceof RgbaPanel rp) {
                        int[] c = parseInts(toStr(ctx, val));
                        rp.setRgba(new Color(c[0], c[1], c[2], c.length >= 4 ? c[3] : 255));
                    }
                }
                case "arc" -> {
                    if (handle instanceof RgbaPanel rp) rp.setArc((int) toLong(ctx, val));
                }
                case "fg" -> {
                    Color color = parseHexColor(toStr(ctx, val));
                    if (handle instanceof Component c) c.setForeground(color);
                }
                case "no-border" -> {
                    if (handle instanceof AbstractButton b && MeowBoolValue.isTruthy(val)) {
                        b.setBorderPainted(false);
                        b.setContentAreaFilled(true);
                        b.setFocusPainted(false);
                    } else if (handle instanceof JComponent c && MeowBoolValue.isTruthy(val)) {
                        c.setBorder(BorderFactory.createEmptyBorder());
                    }
                }
                case "border-empty" -> {
                    if (handle instanceof JComponent c) {
                        int[] pad = parseInts(toStr(ctx, val));
                        Border b = pad.length == 4
                                ? new EmptyBorder(pad[0], pad[1], pad[2], pad[3])
                                : (pad.length == 2 ? new EmptyBorder(pad[0], pad[1], pad[0], pad[1])
                                : new EmptyBorder(pad[0], pad[0], pad[0], pad[0]));
                        c.setBorder(b);
                    }
                }
                case "border-matte" -> {
                    if (handle instanceof JComponent c) {
                        String[] parts = toStr(ctx, val).split(",");
                        int t = Integer.parseInt(parts[0].trim());
                        int l = Integer.parseInt(parts[1].trim());
                        int b = Integer.parseInt(parts[2].trim());
                        int r = Integer.parseInt(parts[3].trim());
                        Color col = parseHexColor(parts[4].trim());
                        c.setBorder(new MatteBorder(t, l, b, r, col));
                    }
                }
                case "border-card" -> {
                    if (handle instanceof JComponent c) {
                        String[] parts = toStr(ctx, val).split(",");
                        Color line = parts.length >= 1 ? parseHexColor(parts[0].trim()) : new Color(0xDCE1E8);
                        int pad = parts.length >= 2 ? Integer.parseInt(parts[1].trim()) : 12;
                        c.setBorder(new CompoundBorder(new LineBorder(line, 1, true), new EmptyBorder(pad, pad, pad, pad)));
                    }
                }
                case "pref-size" -> {
                    if (handle instanceof JComponent c) {
                        int[] wh = parseInts(toStr(ctx, val));
                        c.setPreferredSize(new Dimension(wh[0], wh[1]));
                    }
                }
                case "max-size" -> {
                    if (handle instanceof JComponent c) {
                        int[] wh = parseInts(toStr(ctx, val));
                        c.setMaximumSize(new Dimension(wh[0], wh[1]));
                    }
                }
                case "min-size" -> {
                    if (handle instanceof JComponent c) {
                        int[] wh = parseInts(toStr(ctx, val));
                        c.setMinimumSize(new Dimension(wh[0], wh[1]));
                    }
                }
                case "font" -> {
                    if (handle instanceof Component c) {
                        String[] parts = toStr(ctx, val).split(",");
                        int size = Integer.parseInt(parts[0].trim());
                        boolean bold = parts.length >= 2 && "bold".equalsIgnoreCase(parts[1].trim());
                        boolean mono = parts.length >= 3 && "mono".equalsIgnoreCase(parts[2].trim());
                        c.setFont(mono ? new Font(Font.MONOSPACED, bold ? Font.BOLD : Font.PLAIN, size)
                                : pickUiFont(size, bold ? Font.BOLD : Font.PLAIN));
                    }
                }
                case "align-x" -> {
                    if (handle instanceof JComponent c) {
                        String a = toStr(ctx, val).toLowerCase();
                        float f = switch (a) {
                            case "left" -> Component.LEFT_ALIGNMENT;
                            case "right" -> Component.RIGHT_ALIGNMENT;
                            default -> Component.CENTER_ALIGNMENT;
                        };
                        c.setAlignmentX(f);
                    }
                }
                case "h-align" -> {
                    String a = toStr(ctx, val).toLowerCase();
                    int align = switch (a) {
                        case "left" -> SwingConstants.LEFT;
                        case "right" -> SwingConstants.RIGHT;
                        default -> SwingConstants.CENTER;
                    };
                    if (handle instanceof JLabel l) l.setHorizontalAlignment(align);
                    else if (handle instanceof AbstractButton b) b.setHorizontalAlignment(align);
                }
                case "tooltip" -> {
                    if (handle instanceof JComponent c) c.setToolTipText(toStr(ctx, val));
                }
                case "cursor-hand" -> {
                    if (handle instanceof Component c && MeowBoolValue.isTruthy(val)) {
                        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    }
                }
                case "icon-file" -> {
                    Path p = Path.of(toStr(ctx, val));
                    if (Files.isRegularFile(p)) {
                        try {
                            BufferedImage img = ImageIO.read(p.toFile());
                            if (img != null) {
                                if (handle instanceof JFrame f) f.setIconImage(img);
                                else if (handle instanceof JLabel l) l.setIcon(new ImageIcon(img));
                                else if (handle instanceof AbstractButton b) b.setIcon(new ImageIcon(img));
                            }
                        } catch (Exception ignored) {}
                    }
                }
                case "flat-style" -> {
                    if (handle instanceof JComponent c) {
                        c.putClientProperty("FlatLaf.style", toStr(ctx, val));
                    }
                }
                case "repaint" -> {
                    if (handle instanceof Component c) {
                        c.revalidate();
                        c.repaint();
                    }
                }
                default -> {}
            }
            return arg(args, 0);
        });

        registerFn("ui-on", 0x900016, (ctx, args) -> {
            Object handle = asObj(arg(args, 0), Object.class);
            String event = toStr(ctx, arg(args, 1)).toLowerCase();
            MeowFunction fn = asFn(arg(args, 2));
            if ("click".equals(event)) {
                if (handle instanceof AbstractButton b) {
                    b.addActionListener(e -> invokeCallback(ctx, fn, List.of()));
                } else if (handle instanceof Component c) {
                    c.addMouseListener(new MouseAdapter() {
                        @Override
                        public void mouseClicked(MouseEvent e) {
                            if (SwingUtilities.isLeftMouseButton(e)) invokeCallback(ctx, fn, List.of());
                        }
                    });
                }
            } else if ("enter".equals(event) && handle instanceof JTextField tf) {
                tf.addActionListener(e -> invokeCallback(ctx, fn, List.of(MeowText.of(tf.getText()))));
            } else if ("double-click".equals(event) && handle instanceof JList<?> jl) {
                jl.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (e.getClickCount() == 2 && jl.getSelectedValue() != null) {
                            invokeCallback(ctx, fn, List.of(MeowText.of(jl.getSelectedValue().toString())));
                        }
                    }
                });
            } else if ("close".equals(event) && handle instanceof JFrame f) {
                f.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosing(WindowEvent e) {
                        invokeCallback(ctx, fn, List.of());
                    }
                });
            }
            return arg(args, 0);
        });

        registerFn("ui-dialog-info", 0x900017, (ctx, args) -> {
            Component parent = args.get(0) == MeowUnit.UNIT ? null : asObj(args.get(0), Component.class);
            JOptionPane.showMessageDialog(parent, toStr(ctx, arg(args, 2)), toStr(ctx, arg(args, 1)), JOptionPane.INFORMATION_MESSAGE);
            return MeowUnit.UNIT;
        });

        registerFn("ui-dialog-error", 0x900018, (ctx, args) -> {
            Component parent = args.get(0) == MeowUnit.UNIT ? null : asObj(args.get(0), Component.class);
            JOptionPane.showMessageDialog(parent, toStr(ctx, arg(args, 2)), toStr(ctx, arg(args, 1)), JOptionPane.ERROR_MESSAGE);
            return MeowUnit.UNIT;
        });

        registerFn("ui-dialog-confirm", 0x900019, (ctx, args) -> {
            Component parent = args.get(0) == MeowUnit.UNIT ? null : asObj(args.get(0), Component.class);
            int res = JOptionPane.showConfirmDialog(parent, toStr(ctx, arg(args, 2)), toStr(ctx, arg(args, 1)), JOptionPane.YES_NO_OPTION);
            return MeowBoolValue.of(res == JOptionPane.YES_OPTION);
        });

        registerFn("ui-dialog-input", 0x90001A, (ctx, args) -> {
            Component parent = args.get(0) == MeowUnit.UNIT ? null : asObj(args.get(0), Component.class);
            String title = toStr(ctx, arg(args, 1));
            String msg = toStr(ctx, arg(args, 2));
            String def = args.size() >= 4 ? toStr(ctx, args.get(3)) : "";
            Object res = JOptionPane.showInputDialog(parent, msg, title, JOptionPane.PLAIN_MESSAGE, null, null, def);
            return res == null ? MeowUnit.UNIT : MeowText.of(res.toString());
        });

        registerFn("ui-dialog-dir", 0x90001B, (ctx, args) -> {
            Component parent = args.get(0) == MeowUnit.UNIT ? null : asObj(args.get(0), Component.class);
            String title = toStr(ctx, arg(args, 1));
            JFileChooser fc = new JFileChooser();
            fc.setDialogTitle(title);
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) {
                File dir = new File(toStr(ctx, args.get(2)));
                if (dir.exists()) fc.setCurrentDirectory(dir);
            }
            if (fc.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                return MeowText.of(fc.getSelectedFile().getAbsolutePath());
            }
            return MeowUnit.UNIT;
        });

        registerFn("ui-dialog-file", 0x90001C, (ctx, args) -> {
            Component parent = args.get(0) == MeowUnit.UNIT ? null : asObj(args.get(0), Component.class);
            String title = toStr(ctx, arg(args, 1));
            JFileChooser fc = new JFileChooser();
            fc.setDialogTitle(title);
            fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
            if (args.size() >= 3 && args.get(2) != MeowUnit.UNIT) {
                File f = new File(toStr(ctx, args.get(2)));
                if (f.exists()) fc.setCurrentDirectory(f.isDirectory() ? f : f.getParentFile());
            }
            if (fc.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                return MeowText.of(fc.getSelectedFile().getAbsolutePath());
            }
            return MeowUnit.UNIT;
        });

        // Secondary window (e.g. Log Window)
        registerFn("ui-window", 0x90001D, (ctx, args) -> {
            String title = toStr(ctx, arg(args, 0));
            int w = (int) toLong(ctx, arg(args, 1));
            int h = (int) toLong(ctx, arg(args, 2));
            JFrame frame = new JFrame(title);
            frame.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
            frame.setSize(w, h);
            frame.setLayout(new BorderLayout());
            return new MeowObject("frame", frame);
        });

        // Undecorated custom-chrome window
        registerFn("ui-frame-undecorated", 0x90001E, (ctx, args) -> {
            String title = toStr(ctx, arg(args, 0));
            int w = (int) toLong(ctx, arg(args, 1));
            int h = (int) toLong(ctx, arg(args, 2));
            JFrame frame = new JFrame(title);
            frame.setUndecorated(true);
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            frame.setSize(w, h);
            frame.setMinimumSize(new Dimension(Math.min(w, 800), Math.min(h, 480)));
            JPanel root = new JPanel(new BorderLayout());
            root.setBorder(new LineBorder(new Color(0x90A4AE), 1));
            frame.setContentPane(root);
            return new MeowObject("frame", frame);
        });

        // Window actions & drag handle
        registerFn("ui-win-action", 0x90001F, (ctx, args) -> {
            JFrame frame = asObj(arg(args, 0), JFrame.class);
            String action = toStr(ctx, arg(args, 1)).toLowerCase();
            switch (action) {
                case "minimize" -> frame.setState(Frame.ICONIFIED);
                case "maximize" -> {
                    int st = frame.getExtendedState();
                    if ((st & Frame.MAXIMIZED_BOTH) != 0) frame.setExtendedState(Frame.NORMAL);
                    else frame.setExtendedState(Frame.MAXIMIZED_BOTH);
                }
                case "close" -> {
                    frame.dispose();
                    System.exit(0);
                }
                case "hide" -> frame.setVisible(false);
                case "drag" -> {
                    Component handle = asObj(arg(args, 2), Component.class);
                    final Point[] dragOffset = {null};
                    handle.addMouseListener(new MouseAdapter() {
                        @Override
                        public void mousePressed(MouseEvent e) {
                            dragOffset[0] = e.getPoint();
                        }
                    });
                    handle.addMouseMotionListener(new MouseMotionAdapter() {
                        @Override
                        public void mouseDragged(MouseEvent e) {
                            if (dragOffset[0] != null) {
                                Point screen = e.getLocationOnScreen();
                                frame.setLocation(screen.x - dragOffset[0].x, screen.y - dragOffset[0].y);
                            }
                        }
                    });
                }
                default -> {}
            }
            return MeowUnit.UNIT;
        });

        // Cover-scaled background image container
        registerFn("ui-bg-panel", 0x900020, (ctx, args) -> {
            String layout = args.isEmpty() ? "border" : toStr(ctx, args.get(0)).toLowerCase();
            BgImagePanel bp = new BgImagePanel(new BorderLayout());
            applyLayout(bp, layout, 0, 0);
            if (args.size() >= 2 && args.get(1) != MeowUnit.UNIT) {
                bp.setImagePath(toStr(ctx, args.get(1)));
            }
            return new MeowObject("bg-panel", bp);
        });

        // True alpha-blended translucent container
        registerFn("ui-rgba-panel", 0x900021, (ctx, args) -> {
            String layout = toStr(ctx, arg(args, 0)).toLowerCase();
            int r = (int) toLong(ctx, arg(args, 1));
            int g = (int) toLong(ctx, arg(args, 2));
            int b = (int) toLong(ctx, arg(args, 3));
            int a = (int) toLong(ctx, arg(args, 4));
            int arc = args.size() >= 6 ? (int) toLong(ctx, args.get(5)) : 0;
            RgbaPanel rp = new RgbaPanel(new BorderLayout(), new Color(r, g, b, a), arc);
            applyLayout(rp, layout, 0, 0);
            return new MeowObject("rgba-panel", rp);
        });

        // Popup menu anchored above/below a component
        registerFn("ui-popup-menu", 0x900022, (ctx, args) -> {
            Component anchor = asObj(arg(args, 0), Component.class);
            MeowList items = asList(arg(args, 1));
            MeowFunction onPick = asFn(arg(args, 2));
            boolean showAbove = args.size() >= 4 && MeowBoolValue.isTruthy(args.get(3));
            JPopupMenu menu = new JPopupMenu();
            for (MeowValue v : items.values()) {
                String label = toStr(ctx, v);
                JMenuItem mi = new JMenuItem(label);
                mi.setFont(pickUiFont(13, Font.PLAIN));
                mi.addActionListener(e -> invokeCallback(ctx, onPick, List.of(MeowText.of(label))));
                menu.add(mi);
            }
            Dimension pref = menu.getPreferredSize();
            int y = showAbove ? -pref.height - 4 : anchor.getHeight() + 2;
            int x = Math.min(0, anchor.getWidth() - pref.width);
            menu.show(anchor, x, y);
            return MeowUnit.UNIT;
        });

        // Smooth-scaled image label
        registerFn("ui-image-label", 0x900023, (ctx, args) -> {
            String path = toStr(ctx, arg(args, 0));
            int w = (int) toLong(ctx, arg(args, 1));
            int h = (int) toLong(ctx, arg(args, 2));
            JLabel lbl = new JLabel();
            lbl.setPreferredSize(new Dimension(w, h));
            lbl.setMinimumSize(new Dimension(w, h));
            lbl.setMaximumSize(new Dimension(w, h));
            try {
                Path p = Path.of(path);
                if (Files.isRegularFile(p)) {
                    BufferedImage src = ImageIO.read(p.toFile());
                    if (src != null) {
                        Image scaled = src.getScaledInstance(w, h, Image.SCALE_SMOOTH);
                        lbl.setIcon(new ImageIcon(scaled));
                    }
                }
            } catch (Exception ignored) {}
            return new MeowObject("label", lbl);
        });

        // Generic 2D vector/pixel image renderer to PNG
        registerFn("ui-paint-image", 0x900024, (ctx, args) -> {
            Path dest = Path.of(toStr(ctx, arg(args, 0)));
            int w = (int) toLong(ctx, arg(args, 1));
            int h = (int) toLong(ctx, arg(args, 2));
            MeowList cmds = asList(arg(args, 3));
            try {
                BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                for (MeowValue item : cmds.values()) {
                    if (!(item instanceof MeowList c) || c.values().isEmpty()) continue;
                    String op = toStr(ctx, c.values().get(0)).toLowerCase();
                    switch (op) {
                        case "gradient" -> {
                            int x = (int) toLong(ctx, c.values().get(1));
                            int y = (int) toLong(ctx, c.values().get(2));
                            int rw = (int) toLong(ctx, c.values().get(3));
                            int rh = (int) toLong(ctx, c.values().get(4));
                            Color c1 = parseHexColor(toStr(ctx, c.values().get(5)));
                            Color c2 = parseHexColor(toStr(ctx, c.values().get(6)));
                            g2.setPaint(new GradientPaint(x, y, c1, x, y + rh, c2));
                            g2.fillRect(x, y, rw, rh);
                        }
                        case "rect" -> {
                            int x = (int) toLong(ctx, c.values().get(1));
                            int y = (int) toLong(ctx, c.values().get(2));
                            int rw = (int) toLong(ctx, c.values().get(3));
                            int rh = (int) toLong(ctx, c.values().get(4));
                            g2.setColor(parseHexColor(toStr(ctx, c.values().get(5))));
                            g2.fillRect(x, y, rw, rh);
                        }
                        case "roundrect" -> {
                            int x = (int) toLong(ctx, c.values().get(1));
                            int y = (int) toLong(ctx, c.values().get(2));
                            int rw = (int) toLong(ctx, c.values().get(3));
                            int rh = (int) toLong(ctx, c.values().get(4));
                            int arc = (int) toLong(ctx, c.values().get(5));
                            g2.setColor(parseHexColor(toStr(ctx, c.values().get(6))));
                            g2.fillRoundRect(x, y, rw, rh, arc, arc);
                        }
                        case "oval" -> {
                            int x = (int) toLong(ctx, c.values().get(1));
                            int y = (int) toLong(ctx, c.values().get(2));
                            int rw = (int) toLong(ctx, c.values().get(3));
                            int rh = (int) toLong(ctx, c.values().get(4));
                            g2.setColor(parseHexColor(toStr(ctx, c.values().get(5))));
                            g2.fillOval(x, y, rw, rh);
                        }
                        case "poly" -> {
                            MeowList xs = asList(c.values().get(1));
                            MeowList ys = asList(c.values().get(2));
                            int n = Math.min(xs.values().size(), ys.values().size());
                            int[] ax = new int[n], ay = new int[n];
                            for (int i = 0; i < n; i++) {
                                ax[i] = (int) toLong(ctx, xs.values().get(i));
                                ay[i] = (int) toLong(ctx, ys.values().get(i));
                            }
                            g2.setColor(parseHexColor(toStr(ctx, c.values().get(3))));
                            g2.fillPolygon(ax, ay, n);
                        }
                        default -> {}
                    }
                }
                g2.dispose();
                if (dest.getParent() != null) Files.createDirectories(dest.getParent());
                ImageIO.write(img, "png", dest.toFile());
                return MeowText.of(dest.toAbsolutePath().toString());
            } catch (Exception e) {
                throw new RuntimeException("ui-paint-image failed: " + e.getMessage(), e);
            }
        });
    }

    private static void applyLayout(JPanel panel, String layout, int gap1, int gap2) {
        switch (layout) {
            case "border" -> panel.setLayout(new BorderLayout(gap1, gap2));
            case "box-y" -> panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            case "box-x" -> panel.setLayout(new BoxLayout(panel, BoxLayout.X_AXIS));
            case "flow-left" -> panel.setLayout(new FlowLayout(FlowLayout.LEFT, gap1, gap2));
            case "flow-right" -> panel.setLayout(new FlowLayout(FlowLayout.RIGHT, gap1, gap2));
            case "flow-center" -> panel.setLayout(new FlowLayout(FlowLayout.CENTER, gap1, gap2));
            case "card" -> panel.setLayout(new CardLayout());
            case "grid" -> {
                int rows = (gap1 <= 0 && gap2 <= 0) ? 1 : Math.max(0, gap1);
                int cols = (gap1 <= 0 && gap2 <= 0) ? 0 : Math.max(0, gap2);
                panel.setLayout(new GridLayout(rows, cols, 12, 12));
            }
            default -> panel.setLayout(new BorderLayout(gap1, gap2));
        }
    }

    private static void invokeCallback(MeowContext ctx, MeowFunction fn, List<MeowValue> args) {
        try {
            fn.applyValues(ctx, args);
        } catch (Throwable t) {
            t.printStackTrace();
            JOptionPane.showMessageDialog(null, t.getMessage() != null ? t.getMessage() : t.toString(), "HMCL Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static Font pickUiFont(int size, int style) {
        String os = System.getProperty("os.name", "").toLowerCase();
        String family = os.contains("win") ? "Microsoft YaHei UI" : (os.contains("mac") ? "PingFang SC" : Font.SANS_SERIF);
        return new Font(family, style, size);
    }

    private static Color parseHexColor(String hex) {
        String s = hex.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() == 8) {
            int argb = (int) Long.parseLong(s, 16);
            return new Color(argb, true);
        }
        return new Color(Integer.parseInt(s, 16));
    }

    private static int[] parseInts(String csv) {
        String[] parts = csv.split(",");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i].trim());
        return out;
    }

    private static <T> T asObj(MeowValue v, Class<T> type) {
        if (v instanceof MeowObject obj) return obj.as(type);
        throw new IllegalArgumentException("Expected UI object " + type.getSimpleName() + ", got " + v);
    }

    private static Container asContainer(MeowValue v) {
        if (v instanceof MeowObject obj) {
            if (obj.handle() instanceof JFrame f) return f.getContentPane();
            if (obj.handle() instanceof Container c) return c;
        }
        throw new IllegalArgumentException("Expected UI container, got " + v);
    }

    private GuiStdlib() {}
}
