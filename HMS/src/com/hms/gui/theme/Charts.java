package com.hms.gui.theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * Small charts drawn with plain Java2D.
 * <p>
 * The assignment forbids third-party libraries, and Swing ships no charting, so
 * these are painted by hand. Two shapes cover everything the dashboards need: a
 * horizontal bar chart for counts, and a line chart for a reading over time.
 */
public final class Charts {

    private Charts() { /* static factory - never instantiated */ }

    /** One labelled value in a bar chart. */
    public static final class Bar {
        final String label;
        final double value;
        final Color colour;
        public Bar(String label, double value, Color colour) {
            this.label = label; this.value = value; this.colour = colour;
        }
    }

    /** A horizontal bar chart sized to the number of bars it holds. */
    public static JComponent barChart(List<Bar> bars, int width) {
        final List<Bar> data = new ArrayList<>(bars);
        final int rowH = 26;
        JComponent c = new JComponent() {
            private static final long serialVersionUID = 1L;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                double max = 1;
                for (Bar b : data) max = Math.max(max, b.value);

                int labelW = 132;
                int valueW = 46;
                int trackX = labelW + 8;
                int trackW = Math.max(40, getWidth() - trackX - valueW - 8);

                g2.setFont(Theme.FONT_SMALL);
                for (int i = 0; i < data.size(); i++) {
                    Bar b = data.get(i);
                    int y = i * rowH + 4;

                    g2.setColor(Theme.TEXT_DARK);
                    String label = b.label;
                    while (g2.getFontMetrics().stringWidth(label) > labelW && label.length() > 3) {
                        label = label.substring(0, label.length() - 2);
                    }
                    g2.drawString(label, 0, y + 14);

                    g2.setColor(Theme.BACKGROUND);
                    g2.fillRoundRect(trackX, y + 3, trackW, 14, 7, 7);

                    int w = (int) Math.round(trackW * (b.value / max));
                    g2.setColor(b.colour);
                    g2.fillRoundRect(trackX, y + 3, Math.max(3, w), 14, 7, 7);

                    g2.setColor(Theme.TEXT_MUTED);
                    g2.drawString(trim(b.value), trackX + trackW + 8, y + 14);
                }
                g2.dispose();
            }
        };
        c.setOpaque(false);
        c.setPreferredSize(new Dimension(width, Math.max(rowH, data.size() * rowH + 8)));
        return c;
    }

    /**
     * A line chart of one series over time.
     *
     * @param points  the values, oldest first
     * @param labels  x-axis captions, same length as {@code points}
     * @param colour  line colour
     * @param band    optional shaded reference band as {lo, hi}, or {@code null}
     */
    public static JComponent lineChart(List<Double> points, List<String> labels,
                                       Color colour, double[] band,
                                       int width, int height) {
        final List<Double> data = new ArrayList<>(points);
        final List<String> caps = new ArrayList<>(labels);
        final double[] refBand = band == null ? null : band.clone();
        JComponent c = new JComponent() {
            private static final long serialVersionUID = 1L;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int padL = 38, padR = 10, padT = 10, padB = 22;
                int w = getWidth() - padL - padR;
                int h = getHeight() - padT - padB;
                if (w <= 0 || h <= 0 || data.isEmpty()) { g2.dispose(); return; }

                double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
                for (double v : data) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
                if (refBand != null) { lo = Math.min(lo, refBand[0]); hi = Math.max(hi, refBand[1]); }
                double pad = Math.max(1, (hi - lo) * 0.15);
                lo -= pad; hi += pad;
                final double span = Math.max(0.001, hi - lo);

                // reference band, drawn first so the series sits on top
                if (refBand != null) {
                    int yTop = padT + (int) ((hi - refBand[1]) / span * h);
                    int yBot = padT + (int) ((hi - refBand[0]) / span * h);
                    g2.setColor(Theme.SUCCESS_BG);
                    g2.fillRect(padL, yTop, w, Math.max(1, yBot - yTop));
                }

                g2.setColor(Theme.BORDER);
                g2.drawLine(padL, padT, padL, padT + h);
                g2.drawLine(padL, padT + h, padL + w, padT + h);

                g2.setFont(Theme.FONT_SMALL);
                g2.setColor(Theme.TEXT_MUTED);
                g2.drawString(trim(hi), 2, padT + 9);
                g2.drawString(trim(lo), 2, padT + h);

                int n = data.size();
                int[] xs = new int[n];
                int[] ys = new int[n];
                for (int i = 0; i < n; i++) {
                    xs[i] = padL + (n == 1 ? w / 2 : i * w / (n - 1));
                    ys[i] = padT + (int) ((hi - data.get(i)) / span * h);
                }

                g2.setColor(colour);
                g2.setStroke(new BasicStroke(2f));
                for (int i = 0; i < n - 1; i++) g2.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
                for (int i = 0; i < n; i++) g2.fillOval(xs[i] - 3, ys[i] - 3, 6, 6);

                // x captions: first and last only, so they never overlap
                g2.setColor(Theme.TEXT_MUTED);
                if (!caps.isEmpty()) {
                    g2.drawString(caps.get(0), padL, getHeight() - 6);
                    if (caps.size() > 1) {
                        String last = caps.get(caps.size() - 1);
                        int lw = g2.getFontMetrics().stringWidth(last);
                        g2.drawString(last, padL + w - lw, getHeight() - 6);
                    }
                }
                g2.dispose();
            }
        };
        c.setOpaque(false);
        c.setPreferredSize(new Dimension(width, height));
        return c;
    }

    /** Formats a number without a trailing ".0". */
    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.1f", v);
    }
}
