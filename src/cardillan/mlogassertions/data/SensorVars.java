    package cardillan.mlogassertions.data;

    import arc.func.Cons;
    import cardillan.mlogassertions.Text;
    import mindustry.Vars;
    import mindustry.ctype.Content;
    import mindustry.ctype.MappableContent;
    import mindustry.gen.Building;
    import mindustry.logic.LAccess;
    import mindustry.logic.LVar;
    import mindustry.logic.Senseable;

    import static cardillan.mlogassertions.MlogDevTools.s;

    public class SensorVars extends BaseVariableValues {
    protected static LAccess[] accesses = getAccesses();
    protected static String[] accessLabels = new String[accesses.length];
    protected static String[] itemLabels = new String[Vars.content.items().size];
    protected static String[] liquidLabels = new String[Vars.content.liquids().size];
    protected static MappableContent[] items = new MappableContent[Vars.content.items().size];
    protected static MappableContent[] liquids = new MappableContent[Vars.content.liquids().size];

    private static LAccess[] getAccesses() {
        LAccess[] result = new LAccess[LAccess.all.length - 4];
        int target = 0;
        for (LAccess access : LAccess.all) {
            switch (access) {
                case cameraX, cameraY, cameraWidth, cameraHeight -> { }
                default -> result[target++] = access;
            }
        }
        return result;
    }

    static {
        for (int i = 0; i < accessLabels.length; i++) {
            accessLabels[i] = s(" @" + accesses[i].name() + " ");
        }

        for (int i = 0; i < itemLabels.length; i++) {
            items[i] = Vars.content.items().get(i);
            itemLabels[i] = s(" @" + items[i].name + " ");
        }
        for (int i = 0; i < liquidLabels.length; i++) {
            liquids[i] = Vars.content.liquids().get(i);
            liquidLabels[i] = s(" @" + liquids[i].name + " ");
        }
    }

    public final int length;
    public final Content[] contents;
    public final String[] labels;
    private final int[] viewIndices;
    private int viewLength;

    public SensorVars(Senseable entity) {
        super(entity);

        length = accessLabels.length
                + (hasItems() ? itemLabels.length : 0)
                + (hasLiquids() ? liquidLabels.length : 0);

        contents = new Content[length - accessLabels.length];
        labels = new String[length];
        viewIndices = new int[length];
        viewLength = length;

        System.arraycopy(accessLabels, 0, labels, 0, accessLabels.length);
        int index = 0;
        if (hasItems()) {
            System.arraycopy(items, 0, contents, index, items.length);
            System.arraycopy(itemLabels, 0, labels, accessLabels.length + index, itemLabels.length);
            index += itemLabels.length;
        }
        if (hasLiquids()) {
            System.arraycopy(liquids, 0, contents, index, liquids.length);
            System.arraycopy(liquidLabels, 0, labels, accessLabels.length + index, liquidLabels.length);
        }

        for(int i = 0; i < length; i++) viewIndices[i] = i;
    }

    private boolean hasItems() {
        return entity instanceof Building && ((Building)entity).block.hasItems;
    }

    private boolean hasLiquids() {
        return entity instanceof Building && ((Building)entity).block.hasLiquids;
    }

    @Override
    public EntityDataType dataType() {
        return EntityDataType.entity;
    }

    protected int realIndex(int index) {
        return viewIndices[index];
    }

    @Override
    public int size() {
        return viewLength;
    }

    @Override
    public String label(int index, boolean hex) {
        return labels[realIndex(index)];
    }

    @Override
    public Integer variableKey(int index) {
        // Use the real (unfiltered) index so marks survive filtering.
        return realIndex(index);
    }

    @Override
    public boolean isObj(int index) {
        int i = realIndex(index);
        return i >= accessLabels.length ? LVar.invalid(entity.sense(contents[i - accessLabels.length]))
                : entity.senseObject(accesses[i]) != Senseable.noSensed || LVar.invalid(entity.sense(accesses[i]));
    }

    @Override
    public boolean isLink(int index) {
        return false;
    }

    @Override
    public Object obj(int index) {
        int i = realIndex(index);
        if (i >= accessLabels.length) {
            return null;
        } else {
            Object result = entity.senseObject(accesses[i]);
            return result == Senseable.noSensed ? null : result;
        }
    }

    @Override
    public double num(int index) {
        int i = realIndex(index);
        double value = i >= accessLabels.length ? entity.sense(contents[i - accessLabels.length]) : entity.sense(accesses[i]);
        return Double.isNaN(value) ? 0 : value;
    }

    @Override
    public String textBuffer() {
        return "";
    }

    @Override
    public void clear() {
        // Do nothing
    }

    @Override
    public void setView(boolean sorted, boolean filtered, boolean hideLinks) {
        setView(sorted, filtered, hideLinks, "");
    }

    @Override
    public void setView(boolean sorted, boolean filtered, boolean hideLinks, String search) {
        // Sensor vars have a fixed layout; only name filtering is supported.
        // Filtering is handled by rebuilding the view as a sparse selection.
        String[] tokens = Text.searchTokens(search);
        if (tokens.length == 0) {
            // reset to full view
            // length/labels/contents represent full set; we use index mapping via view arrays
            viewLength = length;
            for (int i = 0; i < length; i++) viewIndices[i] = i;
            return;
        }

        viewLength = 0;
        for (int i = 0; i < length; i++) {
            if (Text.containsAnyToken(labels[i], tokens)) {
                viewIndices[viewLength++] = i;
            }
        }
    }

    @Override
    public void eachObject(Cons<Object> getter) {
        for (int index = 0; index < accesses.length; index++) {
            Object value = entity.senseObject(accesses[index]);
            if (value != Senseable.noSensed && value != null) getter.get(value);
        }
    }
}
