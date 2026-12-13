package cardillan.mlogassertions.data;

import arc.func.Cons;
import mindustry.world.blocks.logic.CanvasBlock;
import mindustry.world.blocks.logic.CanvasBlock.CanvasBuild;

import static cardillan.mlogassertions.MlogDevTools.s;

public class CanvasVars extends BaseVariableValues {
    // Share pixel labels across all instances
    public static String[] decLabels = new String[0];
    public static String[] hexLabels = new String[0];

    public final CanvasBuild build;
    public final int canvasSize;
    public final int paletteLength;
    public final int length;

    public CanvasVars(CanvasBuild build) {
        super(build);
        this.build = build;
        // CanvasBlock has multiple instances with different dimensions; use the one this build belongs to.
        CanvasBlock block = (CanvasBlock)build.block;
        canvasSize = block.canvasSize;
        paletteLength = block.palette.length;
        length = canvasSize * canvasSize;

        if (length > decLabels.length) {
            decLabels = new String[length];
            hexLabels = new String[length];
            for (int i = 0; i < length; i++) {
                decLabels[i] = s(" " + i + " ");
                hexLabels[i] = s(" " + Integer.toHexString(i).toUpperCase() + " ");
            }
        }
    }

    @Override
    public EntityDataType dataType() {
        return EntityDataType.canvas;
    }

    @Override
    public int size() {
        return length;
    }

    @Override
    public String label(int index, boolean hex) {
        return hex ? hexLabels[index] : decLabels[index];
    }

    @Override
    public Integer variableKey(int index) {
        return index;
    }

    @Override
    public boolean isObj(int index) {
        return false;
    }

    @Override
    public boolean isLink(int index) {
        return false;
    }

    @Override
    public Object obj(int index) {
        return null;
    }

    @Override
    public double num(int index) {
        return build.getPixel(index);
    }

    @Override
    public String textBuffer() {
        return "";
    }

    @Override
    public void clear() {
        for (int i = 0; i < length; i++) build.setPixel(i, 0);
    }

    @Override
    public void set(int index, double value) {
        if (index < 0 || index >= length || !Double.isFinite(value)) return;

        int pixel = (int)value;
        if (pixel != value || pixel < 0 || pixel >= paletteLength) return;

        build.setPixel(index, pixel);
    }

    @Override
    public void set(int index, Object value) {
        // Canvas pixels are numeric palette indices only.
    }

    @Override
    public void setView(boolean sorted, boolean filtered, boolean hideLinks) {
        // Do nothing
    }

    @Override
    public void eachObject(Cons<Object> getter) {
        // Canvas pixels never contain object references.
    }
}
