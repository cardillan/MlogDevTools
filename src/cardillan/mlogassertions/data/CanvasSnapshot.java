package cardillan.mlogassertions.data;

import arc.struct.Seq;
import cardillan.mlogassertions.logic.SnapshotType;
import mindustry.logic.LVar;
import mindustry.world.blocks.logic.CanvasBlock.CanvasBuild;

public class CanvasSnapshot extends CanvasVars implements Snapshot {
    public final String name;
    public final SnapshotType type;
    public final int id;
    public final Seq<Snapshot> group;

    public final int[] pixels;
    private final float[] typeDistribution;

    public static CanvasSnapshot create(CanvasBuild build, SnapshotType type, int id, Seq<Snapshot> group, String name) {
        return new CanvasSnapshot(build, type, id, group, name);
    }

    private CanvasSnapshot(CanvasBuild build, SnapshotType type, int id, Seq<Snapshot> group, String name) {
        super(build);
        this.type = type;
        this.id = id;
        this.group = group;
        this.name = name;

        pixels = new int[length];
        for (int i = 0; i < length; i++) {
            pixels[i] = (int)build.getPixel(i);
        }

        typeDistribution = computeTypeDistribution();
    }

    @Override
    public double num(int index) {
        return pixels[index];
    }

    @Override
    public void clear() {
        // Snapshots are immutable
    }

    @Override
    public void set(int index, double value) {
        // Snapshots are immutable
    }

    @Override
    public SnapshotType type() {
        return type;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public int id() {
        return id;
    }

    @Override
    public Seq<Snapshot> group() {
        return group;
    }

    @Override
    public Seq<Snapshot> recording() {
        return null;
    }

    @Override
    public boolean writeTo(VariableValues liveData) {
        if (liveData instanceof CanvasVars canvas) {
            if (canvas.length != length) return false;
            for (int i = 0; i < length; i++) {
                canvas.set(i, pixels[i]);
            }
            return true;
        } else {
            return false;
        }
    }

    @Override
    public float[] typeDistribution() {
        return typeDistribution;
    }

    @Override
    public void setDefaultFilter(LVar[] vars) {
        // Do nothing
    }
}
