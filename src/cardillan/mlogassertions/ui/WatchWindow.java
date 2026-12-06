package cardillan.mlogassertions.ui;

import arc.Core;
import arc.Events;
import arc.graphics.Color;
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
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Scaling;
import arc.util.Time;
import cardillan.mlogassertions.Constants;
import cardillan.mlogassertions.auxiliary.AuxiliaryStore;
import cardillan.mlogassertions.data.WatchVariables;
import cardillan.mlogassertions.data.MemoryVars;
import cardillan.mlogassertions.data.SnapshotManager;
import cardillan.mlogassertions.data.ValueType;
import cardillan.mlogassertions.data.VariableValues;
import mindustry.Vars;
import mindustry.game.EventType;
import mindustry.gen.Building;
import mindustry.gen.Icon;
import mindustry.gen.Tex;
import mindustry.gen.Unit;
import mindustry.graphics.Pal;
import mindustry.logic.LCanvas;
import mindustry.logic.Senseable;
import mindustry.ui.Styles;
import mindustry.world.blocks.logic.LogicBlock.LogicBuild;

import java.util.Comparator;
import java.util.Objects;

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
    private static final float iconSize = 20f;
    private static final float objectWidth = 70f;
    private static final float compactObjectWidth = 55f;
    private static final float nameWidth = 140f;
    private static final float compactNameWidth = 100f;
    private static final float valueWidth = 220f;
    private static final float compactValueWidth = 140f;
    private static final float defaultEdgeDistance = 10f;

    private static Drawable bgEven;
    private static Drawable bgOdd;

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
    private final Seq<Entry> entries = new Seq<>();
    private final Seq<Entry> previous = new Seq<>();
    private final Seq<Row> rows = new Seq<>();

    private boolean compact;
    private boolean dragging;
    private boolean userHidden;
    private float counter = Float.MAX_VALUE;

    private float edgeX = Core.settings.getFloat(Constants.watchWindowX, defaultEdgeDistance);
    private float edgeY = Core.settings.getFloat(Constants.watchWindowY, defaultEdgeDistance);
    private boolean fromRight = Core.settings.getBool(Constants.watchWindowFromRight, false);
    private boolean fromBottom = Core.settings.getBool(Constants.watchWindowFromBottom, false);

    public static void init() {
        if (instance != null) return;
        instance = new WatchWindow();
        instance.build(Vars.ui.hudGroup);

        Events.on(EventType.ResetEvent.class, e -> {
            instance.userHidden = false;
        });
    }

    public static WatchWindow getInstance() {
        return instance;
    }

    public static void toggle() {
        if (instance != null) {
            instance.toggleVisibility();
        }
    }

    public static void onVariableMarked() {
        if (instance != null) {
            instance.userHidden = false;
            instance.counter = Float.MAX_VALUE;
        }
    }

    public void toggleVisibility() {
        if (entries.isEmpty()) return;
        userHidden = !userHidden;
        updateVisibility();
    }

    private void updateVisibility() {
        panel.visible = !userHidden && !entries.isEmpty() && Vars.ui.hudfrag.shown;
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
            t.name = "marked-variables";
            t.touchable = Touchable.childrenOnly;
            t.top().left();

            panel.margin(6f);
            panel.add(dragBand).growY().width(14f).padRight(4f);
            panel.add(rowsTable).top().left();
            panel.visible = false;
            panel.touchable = Touchable.enabled;
            rowsTable.touchable = Touchable.childrenOnly;

            t.add(panel).top().left().pad(10f);
            t.update(() -> {
                updatePosition();
                refresh();
            });
        });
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
        if ((counter += Time.delta) < VarsDialog.updateFrequency) return;
        counter = 0f;

        entries.clear();
        AuxiliaryStore.each(AuxiliaryStore.watchVariables, this::collectEntries);
        entries.sort(entryComparator);

        boolean paused = Vars.state.isPaused();
        for (int i = 0; i < entries.size; i++) {
            Entry entry = entries.get(i);
            Entry prev = findPrevious(previous, entry.object, entry.key);
            if (prev != null) {
                boolean changed = !Objects.equals(entry.objval, prev.objval)
                        || Double.compare(entry.numval, prev.numval) != 0;
                if (changed) {
                    entry.updated = true;
                } else if (!paused) {
                    entry.updated = false;
                } else {
                    entry.updated = prev.updated;
                }
            } else {
                entry.updated = false;
            }
        }

        boolean nowCompact = LCanvas.isCompact();
        boolean compactChanged = nowCompact != compact;
        compact = nowCompact;

        if (!compactChanged && sameStructure(entries, previous)) {
            for (int i = 0; i < rows.size; i++) {
                rows.get(i).set(entries.get(i));
            }
        } else {
            rebuild();
        }

        previous.clear();
        previous.addAll(entries);

        updateVisibility();
    }

    private static Entry findPrevious(Seq<Entry> previous, Senseable object, String key) {
        for (int i = 0; i < previous.size; i++) {
            Entry e = previous.get(i);
            if (e.object == object && e.key.equals(key)) {
                return e;
            }
        }
        return null;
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
        for (String key : watchVariables.keys) {
            int index = findIndex(view, key);
            if (index >= 0) {
                String name = view.label(index, VarsDialog.hex).trim();
                String value = view.formatted(index, VarsDialog.hex, VarsDialog.fullPrecision ? 16 : VarsDialog.significantDigits);
                if (view.type(index) == ValueType.string) {
                    value = VarsDialog.escape(value);
                }
                Object objval = view.obj(index);
                double numval = view.num(index);
                entries.add(new Entry(watchVariables.index, object, key, order, icon, name, value, objval, numval));
            }
            order++;
        }
    }

    private static boolean sameStructure(Seq<Entry> a, Seq<Entry> b) {
        if (a.size != b.size) return false;
        for (int i = 0; i < a.size; i++) {
            Entry ea = a.get(i);
            Entry eb = b.get(i);
            if (ea.object != eb.object || !ea.key.equals(eb.key)) {
                return false;
            }
        }
        return true;
    }

    private void rebuild() {
        rowsTable.clear();
        rows.clear();

        float cellObjectWidth = compact ? compactObjectWidth : objectWidth;
        float cellNameWidth = compact ? compactNameWidth : nameWidth;
        float cellValueWidth = compact ? compactValueWidth : valueWidth;

        for (int i = 0; i < entries.size; i++) {
            Entry entry = entries.get(i);
            Row row = new Row();
            final int rowIndex = i;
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
                                .minWidth(cellObjectWidth)
                                .left();
                    }
                }).left().padRight(6f);

                row.name = t.add(new EllipsisLabel(""))
                        .style(Styles.outlineLabel)
                        .color(Pal.accent)
                        .width(cellNameWidth)
                        .left()
                        .padRight(6f)
                        .get();
                row.name.maxLines(1);
                row.name.touchable = Touchable.disabled;

                row.value = t.add(new EllipsisLabel(""))
                        .style(Styles.outlineLabel)
                        .color(Color.white)
                        .width(cellValueWidth)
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

            row.set(entry);
            rows.add(row);
        }
    }

    private static int findIndex(VariableValues view, String key) {
        if (view instanceof MemoryVars) {
            try {
                int index = Integer.parseInt(key);
                return index >= 0 && index < view.size() ? index : -1;
            } catch (NumberFormatException e) {
                return -1;
            }
        }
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
        final String key;
        final int order;
        final TextureRegion icon;
        final String name;
        final String value;
        final Object objval;
        final double numval;
        boolean updated;

        Entry(int watchIndex, Senseable object, String key, int order, TextureRegion icon, String name, String value, Object objval, double numval) {
            this.watchIndex = watchIndex;
            this.object = object;
            this.key = key;
            this.order = order;
            this.icon = icon;
            this.name = name;
            this.value = value;
            this.objval = objval;
            this.numval = numval;
        }
    }

    private static class Row {
        EllipsisLabel name;
        EllipsisLabel value;
        Senseable object;

        void set(Entry entry) {
            this.object = entry.object;
            name.setText(entry.name);
            value.setText(entry.value);
            value.setAlignment(VarsDialog.alignment);
            value.setColor(entry.updated ? Pal.accent : Color.white);
        }
    }
}
