package nut.test;

import java.lang.reflect.Method;
import org.bukkit.Bukkit;

import static nut.test.AeProbe.*;

/** Synthetic reverse transfers. No tick simulation, refills or direct writes to AE data. */
final class PortProbe {
    static final int GRIDS = 64, DRIVES = 8, TYPES = 32, QUANTITY = 24576;
    static final int Y = 218;
    final boolean fresh;
    final AeProbe kit;
    final Class<?> tags = type("net.minecraft.nbt.NBTTagCompound");
    final Class<?> cfg = type("appeng.api.util.IConfigManager");
    final Class<?> key = type("appeng.api.config.Settings");
    final Method readTag = tags.getMethod("func_74762_e", String.class);
    final Method item = type(STORAGE + "data.IAEItemStack").getMethod("getItemStack");
    final Method populate;
    final Method amount;
    final Object[] filled = new Object[DRIVES];
    final long[] previous = new long[GRIDS];
    final double[] energy = new double[GRIDS];

    PortProbe(AeProbe kit, boolean fresh) throws Exception {
        require(Bukkit.isPrimaryThread(), "port probe thread");
        this.kit = kit;
        this.fresh = fresh;
        populate = kit.aeInv.getMethod("injectItems", kit.aeStack, kit.action, kit.actor);
        amount = kit.aeStack.getMethod("setStackSize", long.class);
    }

    Object build(int drive) throws Exception {
        Object cellStack = kit.newCell(0, 0);
        Object inv = kit.cell.invoke(kit.registry, cellStack, null, kit.items);
        for (int slot = 0; slot < TYPES; ++slot) {
            Object tag = tags.getConstructor().newInstance();
            tags.getMethod("func_74768_a", String.class, int.class).invoke(tag, "NutKind", drive * TYPES + slot + 1);
            Object example = get(kit.samples[0], "func_77946_l");
            kit.stack.getMethod("func_77982_d", tags).invoke(example, tag);
            Object entry = kit.helper.getMethod("createItemStack", kit.stack).invoke(kit.storage, example);
            amount.invoke(entry, (long) QUANTITY);
            Object left = populate.invoke(inv, entry, kit.modulate, kit.actor.getConstructor().newInstance());
            require(left == null, "failed to populate drive " + drive + " slot " + slot);
        }
        return cellStack;
    }

    void mode(Object port, String setting, String name, String value, boolean create) throws Exception {
        Object manager = get(port, "getConfigManager");
        Object option = key.getField(setting).get(null);
        Object expected = type("appeng.api.config." + name).getField(value).get(null);
        if (create) cfg.getMethod("putSetting", key, Enum.class).invoke(manager, option, expected);
        require(cfg.getMethod("getSetting", key).invoke(manager, option) == expected, "setting " + setting);
    }

    Object block(int d, int pos, Object what, boolean create) throws Exception {
        return kit.at(kit.handle(d), 6 + pos, Y, 7, what, create);
    }

    void install(int d) throws Exception {
        block(d, 0, kit.powerBlock, true);
        block(d, 1, kit.driveBlock, true);
        block(d, 2, kit.portBlock, true);
    }

    void supply(int d) throws Exception {
        Object power = block(d, 0, kit.powerBlock, false);
        Object drive = block(d, 1, kit.driveBlock, false);
        Object port = block(d, 2, kit.portBlock, false);
        require((Double) get(power, "getAECurrentPower") == 0 && energy[d] == 0, "port charge");
        energy[d] = (Double) get(power, "getAEMaxPower");
        require((Double) power.getClass().getMethod("injectAEPower", double.class, kit.action)
                .invoke(power, energy[d], kit.modulate) == 0, "port overflow");
        mode(port, "OPERATION_MODE", "OperationMode", "FILL", true);
        mode(port, "FULLNESS_MODE", "FullnessMode", "FULL", true);
        for (int j = 0; j < DRIVES; ++j) {
            require(kit.slot.invoke(drive, j) == null, "occupied drive");
            kit.set.invoke(drive, j, get(filled[j], "func_77946_l"));
        }
        for (int j = 0; j < 2; ++j) kit.set.invoke(port, j, kit.newCell(0, 0));
    }

    long contents(Object handler, long[] sums) throws Exception {
        Object view = kit.list.invoke(handler, kit.helper.getMethod("createItemList").invoke(kit.storage));
        long total = 0;
        for (Object entry : (Iterable<?>) view) {
            Object value = item.invoke(entry);
            require(get(value, "func_77973_b") == kit.kinds[0] && (Integer) get(value, "func_77960_j") == 0,
                    "unexpected item");
            int id = (Integer) readTag.invoke(get(value, "func_77978_p"), "NutKind") - 1;
            long count = (Long) kit.capacity.invoke(entry);
            require(id >= 0 && id < sums.length && count > 0 && count <= QUANTITY, "unexpected quantity or tag");
            sums[id] += count;
            total += count;
        }
        return total;
    }

    void audit(int tick) throws Exception {
        require(Bukkit.isPrimaryThread(), "async port audit");
        long total = 0, digest = 1;
        double charge = 0;
        long min = Long.MAX_VALUE, max = 0;
        for (int d = 0; d < GRIDS; d++) {
            Object power = block(d, 0, kit.powerBlock, false);
            Object drive = block(d, 1, kit.driveBlock, false);
            Object port = block(d, 2, kit.portBlock, false);
            mode(port, "OPERATION_MODE", "OperationMode", "FILL", false);
            mode(port, "FULLNESS_MODE", "FullnessMode", "FULL", false);
            long[] sums = new long[DRIVES * TYPES];
            int cells = 0;
            long moved = 0;
            for (int j = 0; j < 12; ++j) {
                Object current = kit.slot.invoke(port, j);
                if (current == null) continue;
                cells++;
                moved += contents(kit.cell.invoke(kit.registry, current, null, kit.items), sums);
            }
            for (long n : sums) digest = 31 * digest + n;
            for (int j = 0; j < 10; ++j) {
                Object current = kit.slot.invoke(drive, j);
                require((current != null) == (j < DRIVES), "drive slot " + j);
                if (current != null) contents(kit.cellAt.invoke(drive, j), sums);
            }
            for (int i = 0; i < sums.length; ++i) {
                require(sums[i] == QUANTITY, "conservation grid=" + d + " type=" + i + " count=" + sums[i]);
            }
            double currentPower = (Double) get(power, "getAECurrentPower");
            require(cells == 2 && moved > previous[d] && currentPower > 0
                    && (energy[d] == 0 || currentPower < energy[d]), "stalled transfer " + d + " moved=" + moved
                            + " power=" + currentPower + " cells=" + cells);
            previous[d] = moved;
            energy[d] = currentPower;
            min = Math.min(min, moved);
            max = Math.max(max, moved);
            total += moved;
            charge += currentPower;
        }
        System.out.println("AENutFill tick=" + tick + " grids=" + GRIDS + " moved=" + total + " min=" + min
                + " max=" + max + " charge=" + charge + " digest=" + digest);
    }

    void step(int tick) throws Exception {
        if (fresh) {
            if (tick >= 820 && tick < 820 + DRIVES) filled[tick - 820] = build(tick - 820);
            if (tick >= 850 && tick < 850 + GRIDS) install(tick - 850);
            if (tick >= 950 && tick < 950 + GRIDS) supply(tick - 950);
            if (tick == 1390 || tick == 5300) audit(tick);
        } else if (tick == 300 || tick == 1310) audit(tick);
    }
}
