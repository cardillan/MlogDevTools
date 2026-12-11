package cardillan.mlogassertions.ui;

import arc.Core;
import arc.Events;
import arc.graphics.Color;
import arc.graphics.g2d.Font;
import arc.graphics.g2d.GlyphLayout;
import arc.graphics.g2d.TextureRegion;
import arc.input.KeyCode;
import arc.math.Mathf;
import arc.scene.Group;
import arc.scene.event.InputEvent;
import arc.scene.event.InputListener;
import arc.scene.event.Touchable;
import arc.scene.style.Drawable;
import arc.scene.style.TextureRegionDrawable;
import arc.scene.ui.Image;
import arc.scene.ui.ImageButton;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Scaling;
import arc.util.Time;
import cardillan.mlogassertions.Constants;
import cardillan.mlogassertions.auxiliary.AuxiliaryStore;
import cardillan.mlogassertions.data.SnapshotManager;
import cardillan.mlogassertions.data.ValueType;
import cardillan.mlogassertions.data.VariableValues;
import cardillan.mlogassertions.data.WatchVariables;
import mindustry.Vars;
import mindustry.game.EventType;
import mindustry.gen.Building;
import mindustry.gen.Icon;
import mindustry.gen.Tex;
import mindustry.gen.Unit;
import mindustry.graphics.Pal;
import mindustry.logic.Senseable;
import mindustry.ui.Styles;
import mindustry.world.blocks.logic.LogicBlock.LogicBuild;

import java.util.Comparator;

/**
 * A HUD fragment shown on the map that displays variables marked in the {@link VarsDialog}.
 *
 * <p>Three columns are displayed:
 * <ul>
 *     <li>An object id (using {@code Building.id} and {@code Unit.id} according to the object's class)</li>
 *     <li>Variable name (in the format used by the {@link VarsDialog} class)</li>
 *     <li>Variable value (in the format used by the {@link VarsDialog} class)</li>
 * </ul>
 * </p>
 */
public class WatchWindow {
    public static boolean inspecting = false;

    private static final float iconSize = 20f;
    private static final float objectWidth = 70f;
    private static final float minNameWidth = 60f;
    private static final float defaultValueWidth = 220f;
    private static final float minValueWidth = 90f;
    private static final float namePadding = 12f;
    private static final float defaultEdgeDistance = 10f;

    private static Drawable bgEven;
    private static Drawable bgOdd;

    //Explicit comparator instead of Comparator.comparingInt/thenComparingInt: those are
    //Java 8 interface static/default methods. With --min-api 21, d8 desugars them into
    //java.util.Comparator$-CC, which does not exist on Android (NoClassDefFoundError).
    private static final Comparator<Entry> entryComparator = (a, b) -> {
        int result = Integer.compare(typeRank(a.object), typeRank(b.object));
        if (result != 0) return result;
        result = Integer.compare(entityId(a), entityId(b));
        if (result != 0) return result;
        return Integer.compare(a.order, b.order);
    };

    private static WatchWindow instance;

    private final Table panel = new Table(Tex.button);
    private final Table rowsTable = new Table();
    private final Table content = new Table();
    private final Table toolbar = new Table();
    private final Seq<Entry> entries = new Seq<>();
    private final Seq<Row> rows = new Seq<>();

    public static boolean alwaysVisible = Vars.mobile;
    private boolean dragging;
    private boolean userHidden;
    private boolean rowsCollapsed;
    private float counter = Float.MAX_VALUE;
    private int lastWidth = -1;
    private int lastHeight = -1;

    private float edgeX = Core.settings.getFloat(Constants.watchWindowX, defaultEdgeDistance);
    private float edgeY = Core.settings.getFloat(Constants.watchWindowY, defaultEdgeDistance);
    private boolean fromRight = Core.settings.getBool(Constants.watchWindowFromRight, false);
    private boolean fromBottom = Core.settings.getBool(Constants.watchWindowFromBottom, false);

    public static void init() {
        if (instance != null) return;
        instance = new WatchWindow();
        instance.build(Vars.ui.hudGroup);

        Events.on(EventType.ResetEvent.class, e -> {
            WatchVariables.counter = 0;
            instance.userHidden = false;
            instance.rebuild();
        });
    }

    public WatchWindow() {
    }

    public static void toggle() {
        if (instance != null) {
            if (alwaysVisible) {
                instance.toggleRowsVisibility();
            } else {
                instance.toggleVisibility();
            }
        }
    }

    public static void onVariableMarked(boolean added) {
        if (instance != null) {
            instance.rebuild();
            if (added) {
                instance.userHidden = false;
                instance.counter = Float.MAX_VALUE;
            }
        }
    }

    public static void onSettingChanged() {
        if (instance != null) {
            if (!alwaysVisible) {
                instance.rowsCollapsed = false;
            }
            instance.rebuildContent();
            instance.updateVisibility();
        }
    }

    public void toggleVisibility() {
        if (!alwaysVisible && entries.isEmpty()) return;
        userHidden = !userHidden;
        updateVisibility();
    }

    public void toggleRowsVisibility() {
        if (!alwaysVisible) return;
        rowsCollapsed = !rowsCollapsed;
        rebuild();
    }

    private boolean shouldShow() {
        return !userHidden && Vars.ui.hudfrag.shown && (alwaysVisible || !entries.isEmpty());
    }

    private void updateVisibility() {
        panel.visible = shouldShow();
        updatePosition();
    }

    private static Drawable getBgEven() {
        if (bgEven == null) {
            bgEven = ((TextureRegionDrawable) Tex.whiteui).tint(new Color(0.12f, 0.12f, 0.15f, 0.75f));
        }
        return bgEven;
    }

    private static Drawable getBgOdd() {
        if (bgOdd == null) {
            bgOdd = ((TextureRegionDrawable) Tex.whiteui).tint(new Color(0.20f, 0.20f, 0.24f, 0.75f));
        }
        return bgOdd;
    }

    public void build(Group parent) {
        Table dragBand = new Table();
        dragBand.touchable = Touchable.enabled;
        dragBand.background(((TextureRegionDrawable) Tex.whiteui).tint(new Color(0.20f, 0.20f, 0.24f, 0.8f)));

        Image dragIcon = new Image(Icon.moveSmall);
        dragIcon.setScaling(Scaling.fit);
        dragIcon.setColor(Pal.gray);
        dragBand.add(dragIcon).size(12f).center();

        dragBand.addListener(new InputListener() {
            private int dragPointer = -1;
            private float lastStageX;
            private float lastStageY;

            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, KeyCode button) {
                if (dragPointer != -1) return false;
                dragPointer = pointer;
                lastStageX = event.stageX;
                lastStageY = event.stageY;
                dragging = true;
                return true;
            }

            @Override
            public void touchDragged(InputEvent event, float x, float y, int pointer) {
                if (pointer != dragPointer) return;
                float dx = event.stageX - lastStageX;
                float dy = event.stageY - lastStageY;
                lastStageX = event.stageX;
                lastStageY = event.stageY;
                panel.translation.add(dx, dy);
                clampBounds();
            }

            @Override
            public void touchUp(InputEvent event, float x, float y, int pointer, KeyCode button) {
                if (pointer == dragPointer) {
                    dragPointer = -1;
                    dragging = false;
                    clampBounds();
                    storePosition();
                }
            }
        });

        dragBand.update(() -> {
            if (dragging) {
                dragIcon.setColor(Pal.accent);
            } else if (dragBand.hasMouse()) {
                dragIcon.setColor(Color.white);
            } else {
                dragIcon.setColor(Pal.gray);
            }
        });

        parent.fill(t -> {
            t.name = "watched-variables";
            t.touchable = Touchable.childrenOnly;
            t.top().left();

            toolbar.touchable = Touchable.childrenOnly;

            panel.margin(6f);
            panel.add(dragBand).growY().width(14f).padRight(4f);
            content.top().left();
            panel.add(content).top().left();
            panel.visible = false;
            panel.touchable = Touchable.enabled;
            rowsTable.touchable = Touchable.childrenOnly;

            t.add(panel).top().left().pad(10f);
            t.update(() -> {
                updatePosition();
                refresh();
            });
        });

        rebuildContent();
    }

    private void updatePosition() {
        if (dragging || panel.getScene() == null || panel.getWidth() <= 0 || panel.getHeight() <= 0) return;

        float stageW = panel.getScene().getWidth();
        float stageH = panel.getScene().getHeight();
        float maxX = Math.max(0f, stageW - panel.getWidth());
        float maxY = Math.max(0f, stageH - panel.getHeight());

        float x = fromRight ? stageW - edgeX - panel.getWidth() : edgeX;
        float y = fromBottom ? edgeY : stageH - edgeY - panel.getHeight();

        panel.translation.x = Mathf.clamp(x, 0f, maxX) - panel.x;
        panel.translation.y = Mathf.clamp(y, 0f, maxY) - panel.y;
    }

    private void storePosition() {
        if (panel.getScene() == null || panel.getWidth() <= 0 || panel.getHeight() <= 0) return;

        float stageW = panel.getScene().getWidth();
        float stageH = panel.getScene().getHeight();
        float x = panel.x + panel.translation.x;
        float y = panel.y + panel.translation.y;
        float left = Math.max(0f, x);
        float right = Math.max(0f, stageW - x - panel.getWidth());
        float bottom = Math.max(0f, y);
        float top = Math.max(0f, stageH - y - panel.getHeight());

        fromRight = right < left;
        edgeX = fromRight ? right : left;
        fromBottom = bottom < top;
        edgeY = fromBottom ? bottom : top;

        Core.settings.put(Constants.watchWindowX, edgeX);
        Core.settings.put(Constants.watchWindowFromRight, fromRight);
        Core.settings.put(Constants.watchWindowY, edgeY);
        Core.settings.put(Constants.watchWindowFromBottom, fromBottom);
    }

    private void clampBounds() {
        if (panel.getScene() == null || panel.getWidth() <= 0 || panel.getHeight() <= 0) return;
        float stageW = panel.getScene().getWidth();
        float stageH = panel.getScene().getHeight();
        float minX = -panel.x;
        float maxX = Math.max(minX, stageW - panel.x - panel.getWidth());
        float minY = -panel.y;
        float maxY = Math.max(minY, stageH - panel.y - panel.getHeight());
        panel.translation.x = Mathf.clamp(panel.translation.x, minX, maxX);
        panel.translation.y = Mathf.clamp(panel.translation.y, minY, maxY);
    }

    private void refresh() {
        int w = Core.graphics.getWidth();
        int h = Core.graphics.getHeight();
        if (w != lastWidth || h != lastHeight) {
            if (entries.isEmpty()) {
                lastWidth = w;
                lastHeight = h;
            } else if (!dragging) {
                lastWidth = w;
                lastHeight = h;
                rebuild();
            }
        }

        updateVisibility();

        if (Vars.state.isPaused()) return;
        if (entries.isEmpty() || rows.isEmpty()) return;

        if ((counter += Time.delta) < VarsDialog.updateFrequency) return;
        counter = 0f;

        int n = Math.min(entries.size, rows.size);
        boolean update = false;
        for (int i = 0; i < n; i++) {
            rows.get(i).setValue(entries.get(i).update());
            if (!isAlive(rows.get(i).object)) update = true;
        }
        if (update) rebuild(); // Will take effect on the next frame
    }

    private void collectEntries(Senseable object, WatchVariables watchVariables) {
        if (watchVariables.keys.isEmpty() || !isAlive(object)) return;

        if (object instanceof LogicBuild build) {
            if (build.executor == null || build.executor.counter == null) return;
        }

        VariableValues view = SnapshotManager.liveView(object);
        if (!view.valid()) return;

        TextureRegion icon = view.icon();
        int order = 0;
        for (Object key : watchVariables.keys) {
            int index = findIndex(view, key);
            if (index >= 0) {
                String name = view.label(index, VarsDialog.hex).trim();
                String value = view.formatted(index, VarsDialog.hex, VarsDialog.fullPrecision ? 16 : VarsDialog.significantDigits);
                if (view.type(index) == ValueType.string) {
                    value = VarsDialog.escape(value);
                }
                Object objval = view.obj(index);
                double numval = view.num(index);
                entries.add(new Entry(watchVariables.index, object, key, order, icon, view, index, name, value, objval, numval));
            }
            order++;
        }
    }

    private void rebuildContent() {
        toolbar.clear();
        content.clear();

        if (alwaysVisible) {
            ImageButton collapse = toolbar.button(Icon.zoomSmall, Styles.clearTogglei, () -> {
                rowsCollapsed = !rowsCollapsed;
                rebuild();
            }).size(28f).get();
            collapse.update(() -> collapse.setChecked(!rowsCollapsed));

            ImageButton inspect = toolbar.button(Icon.menuSmall, Styles.clearTogglei, () -> inspecting = !inspecting).size(28f).get();
            inspect.update(() -> inspect.setChecked(inspecting));

            content.add(toolbar).left().row();
        }

        content.add(rowsTable).top().left().row();
        rebuild();
    }

    private void rebuild() {
        entries.clear();
        AuxiliaryStore.each(AuxiliaryStore.watchVariables, this::collectEntries);
        entries.sort(entryComparator);

        rowsTable.clear();
        rows.clear();

        if (rowsCollapsed && alwaysVisible) {
            updateVisibility();
            return;
        }

        float cellNameWidth = measureNameWidth();
        float cellValueWidth = defaultValueWidth;
        fitColumns(cellNameWidth, cellValueWidth);
        cellNameWidth = this.computedNameWidth;
        cellValueWidth = this.computedValueWidth;

        for (int i = 0; i < entries.size; i++) {
            Entry entry = entries.get(i);
            Row row = new Row();
            final int rowIndex = i;
            final float nameW = cellNameWidth;
            final float valueW = cellValueWidth;
            rowsTable.table(t -> {
                t.left();
                t.touchable = Touchable.enabled;
                t.background(rowIndex % 2 == 0 ? getBgEven() : getBgOdd());
                t.margin(2f, 4f, 2f, 4f);

                t.table(objectTable -> {
                    objectTable.touchable = Touchable.disabled;
                    if (entry.icon != null) {
                        objectTable.image(entry.icon).size(iconSize).scaling(Scaling.fit).padRight(4f);
                    }
                    int id = entityId(entry);
                    if (id >= 0) {
                        objectTable.add(((char)59530) + String.valueOf(id))
                                .style(Styles.outlineLabel)
                                .color(Color.lightGray)
                                .minWidth(objectWidth)
                                .left();
                    }
                }).left().padRight(6f);

                row.name = t.add(new EllipsisLabel(""))
                        .style(Styles.outlineLabel)
                        .color(Pal.accent)
                        .width(nameW)
                        .left()
                        .padRight(6f)
                        .get();
                row.name.maxLines(1);
                row.name.touchable = Touchable.disabled;

                row.value = t.add(new EllipsisLabel(""))
                        .style(Styles.outlineLabel)
                        .color(Color.white)
                        .width(valueW)
                        .left()
                        .get();
                row.value.maxLines(1);
                row.value.touchable = Touchable.disabled;

                t.clicked(() -> {
                    if (row.object != null && isAlive(row.object)) {
                        VarsDialog.show(row.object);
                    }
                });
            }).growX().left().row();

            row.setValue(entry);
            rows.add(row);
        }
    }

    private float computedNameWidth = minNameWidth;
    private float computedValueWidth = defaultValueWidth;

    private float measureNameWidth() {
        Font font = Styles.outlineLabel.font;
        GlyphLayout layout = new GlyphLayout();
        float max = minNameWidth;
        for (int i = 0; i < entries.size; i++) {
            layout.setText(font, entries.get(i).name);
            if (layout.width > max) max = layout.width;
        }
        return Math.max(minNameWidth, max + namePadding);
    }

    private void fitColumns(float nameWidth, float valueWidth) {
        float stageW = panel.getScene() != null ? panel.getScene().getWidth() : Core.graphics.getWidth();
        // Approximate non-column chrome: drag band, margins, icon+id column, paddings.
        float fixed = 14f + 4f + 12f + 24f + iconSize + objectWidth + 6f + 6f + 20f;
        float available = Math.max(minNameWidth + minValueWidth, stageW * 0.5f - fixed);

        float n = Math.max(minNameWidth, nameWidth);
        float v = Math.max(minValueWidth, valueWidth);
        float total = n + v;

        if (total > available) {
            float excess = total - available;
            if (n > v) {
                float reduce = Math.min(excess, n - v);
                n -= reduce;
                excess -= reduce;
            } else if (v > n) {
                float reduce = Math.min(excess, v - n);
                v -= reduce;
                excess -= reduce;
            }
            if (excess > 0) {
                float minTotal = minNameWidth + minValueWidth;
                float shrinkable = (n + v) - minTotal;
                if (shrinkable > 0) {
                    float ratio = Math.max(0f, 1f - excess / shrinkable);
                    n = minNameWidth + (n - minNameWidth) * ratio;
                    v = minValueWidth + (v - minValueWidth) * ratio;
                } else {
                    n = minNameWidth;
                    v = minValueWidth;
                }
            }
        }

        computedNameWidth = Math.max(minNameWidth, n);
        computedValueWidth = Math.max(minValueWidth, v);
    }

    private static int findIndex(VariableValues view, Object key) {
        if (key instanceof Integer i) return i;

        for (int i = 0; i < view.size(); i++) {
            if (key.equals(view.variableKey(i))) {
                return i;
            }
        }

        return -1;
    }

    private static int typeRank(Senseable object) {
        if (object instanceof Building) return 0;
        if (object instanceof Unit) return 1;
        return 2;
    }

    private static int entityId(Entry entry) {
        return entry.watchIndex;
    }

    private static boolean isAlive(Senseable object) {
        if (object instanceof Building build) {
            return build.isValid();
        } else if (object instanceof Unit unit) {
            return !unit.dead && unit.isAdded();
        }
        return true;
    }

    private static class Entry {
        final int watchIndex;
        final Senseable object;
        final Object key;
        final int order;
        final TextureRegion icon;
        final VariableValues view;
        final int index;
        final String name;
        String value;
        Object objval;
        double numval;
        boolean updated;

        Entry(int watchIndex, Senseable object, Object key, int order, TextureRegion icon, VariableValues view, int index, String name, String value, Object objval, double numval) {
            this.watchIndex = watchIndex;
            this.object = object;
            this.key = key;
            this.order = order;
            this.icon = icon;
            this.view = view;
            this.index = index;
            this.name = name;
            this.value = value;
            this.objval = objval;
            this.numval = numval;
        }

        Entry update() {
            double numval = view.num(index);
            Object objval = view.obj(index);
            if (numval != this.numval || objval != this.objval) {
                this.numval = numval;
                this.objval = objval;
                updated = true;
                value = view.formatted(index, VarsDialog.hex, VarsDialog.fullPrecision ? 16 : VarsDialog.significantDigits);
                if (view.type(index) == ValueType.string) {
                    value = VarsDialog.escape(value);
                }
            } else {
                updated = false;
            }
            return this;
        }
    }

    private static class Row {
        EllipsisLabel name;
        EllipsisLabel value;
        Senseable object;

        void setValue(Entry entry) {
            this.object = entry.object;
            name.setText(entry.name);
            value.setText(entry.value);
            value.setAlignment(VarsDialog.alignment);
            value.setColor(entry.updated ? Pal.accent : Color.white);
        }
    }
}
