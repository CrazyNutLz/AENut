package nut.test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;

import static nut.test.IndustrialProbe.*;

/**
 * A mock recipe caller for genuine stocking buses and drives in the disposable
 * endurance fixture. All extraction and billing are done by GT and AE2.
 */
final class StockingProbe {
    static final int N = 16, Y = 218, START = 6801, STOP = 25200;
    static final int SETUP = 5180, SUPPLY = 5360, CONFIG = 5525;
    final IndustrialProbe.Machine machine;
    final PortProbe fill;
    final AeProbe kit;
    final Class<?> bus = type("gregtech.common.tileentities.machines.MTEHatchInputBusME");
    final Class<?> controller = type("gregtech.api.metatileentity.implementations.MTEMultiBlockBase");
    final Method begin = bus.getMethod("startRecipeProcessing");
    final Method finish = bus.getMethod("endRecipeProcessing", controller);
    final Method read = bus.getMethod("func_70301_a", int.class);
    final Method success = type("gregtech.api.recipe.check.CheckRecipeResult").getMethod("wasSuccessful");
    final Method config, configure;
    final Field count;
    final Object[] power = new Object[N], drive = new Object[N], hatches = new Object[N];
    final int[] requests = new int[N], debits = new int[N];

    StockingProbe(IndustrialProbe gt, PortProbe fill) throws Exception {
        require(Bukkit.isPrimaryThread(), "not a server-thread test");
        this.fill = fill;
        kit = fill.kit;
        count = kit.stack.getField("field_77994_a");
        machine = gt.new Machine(gt.entryStack("Hatch_Input_Bus_ME"));
        config = bus.getMethod("getSlotConfig", int.class);
        configure = bus.getMethod("setSlotConfig", int.class, kit.stack);
    }

    void install(int n) throws Exception {
        int d = 64 + n;
        Object h = kit.handle(d);
        require(Bukkit.getWorld("PERSONAL_DIM_" + (1100 + d)).getPlayers().isEmpty(), "players present");
        power[n] = kit.at(h, 6, Y, 7, kit.powerBlock, true);
        drive[n] = kit.at(h, 7, Y, 7, kit.driveBlock, true);
        Object west = field(type("net.minecraftforge.common.util.ForgeDirection"), "WEST");
        Object tile = machine.at(h, 8, Y, 7, true, west);
        hatches[n] = get(tile, "getMetaTileEntity");
        require(hatches[n].getClass() == bus, "unexpected stocking bus");
    }

    void supply(int n) throws Exception {
        Object battery = power[n];
        require((Double) get(battery, "getAECurrentPower") == 0, "prefunded storage");
        require((Double) battery.getClass().getMethod("injectAEPower", double.class, kit.action)
                .invoke(battery, 16000000d, kit.modulate) == 0, "unexpected storage capacity");
        for (int j = 0; j < 8; ++j) {
            require(kit.slot.invoke(drive[n], j) == null, "occupied drive");
            kit.set.invoke(drive[n], j, get(fill.filled[j], "func_77946_l"));
        }
    }

    static int kind(int i) {
        return (i & 1) == 0 ? 1 + 32 * (i / 2) : 257 + i / 2;
    }

    void setup(int n) throws Exception {
        require((Boolean) get(hatches[n], "isAllowedToWork"), "inactive stocking bus " + n);
        for (int i = 0; i < 16; ++i) {
            Object tag = fill.tags.getConstructor().newInstance();
            fill.tags.getMethod("func_74768_a", String.class, int.class).invoke(tag, "NutKind", kind(i));
            Object sample = get(kit.samples[0], "func_77946_l");
            kit.stack.getMethod("func_77982_d", fill.tags).invoke(sample, tag);
            count.setInt(sample, 1);
            configure.invoke(hatches[n], i, sample);
        }
    }

    int key(Object value) throws Exception {
        require(get(value, "func_77973_b") == kit.kinds[0] && (Integer) get(value, "func_77960_j") == 0,
                "wrong input type");
        return (Integer) fill.readTag.invoke(get(value, "func_77978_p"), "NutKind");
    }

    void process(int n) throws Exception {
        Object b = hatches[n];
        require((Boolean) get(b, "isAllowedToWork"), "lost bus");
        boolean consume = (requests[n] & 1) != 0;
        begin.invoke(b);
        for (int i = 0; i < 16; ++i) {
            Object v = read.invoke(b, i);
            if ((i & 1) == 1) {
                require(v == null, "phantom missing item");
            } else {
                int available = PortProbe.QUANTITY - debits[n];
                require(v != null && count.getInt(v) == available && key(v) == kind(i), "changed bus view");
                // Only modify GT's temporary stack as the recipe caller would.
                // Never edit a cell, the grid or the underlying item records.
                if (consume) count.setInt(v, available - 1);
            }
        }
        // On this pinned GT build only a failed operation consults the
        // controller to stop it. No controller is installed in this fixture.
        // A failure here invalidates the run, including any thrown exception.
        Object result = finish.invoke(b, new Object[]{null});
        require((Boolean) success.invoke(result) && read.invoke(b, 0) == null, "stocking receipt");
        requests[n]++;
        if (consume) debits[n]++;
    }

    void step(int tick) throws Exception {
        if (tick >= SETUP && tick < SETUP + N) install(tick - SETUP);
        if (tick >= SUPPLY && tick < SUPPLY + N) supply(tick - SUPPLY);
        if (tick >= CONFIG && tick < CONFIG + N) setup(tick - CONFIG);
        if (tick >= START && tick <= STOP && (tick - START) % 20 < N) process((tick - START) % 20);
        if (tick == 5800 || tick == 6000 || tick == 15640 || tick == 25600) audit(tick);
    }

    void audit(int tick) throws Exception {
        require(Bukkit.isPrimaryThread(), "async stocking audit");
        int calls = 0, used = 0;
        StringBuilder powers = new StringBuilder();
        for (int n = 0; n < N; ++n) {
            require((tick >= 0 && tick < STOP) || (requests[n] == 920 && debits[n] == 460), "stocking coverage");
            require(debits[n] == requests[n] / 2, "wrong debit schedule");
            long[] sums = new long[256];
            for (int i = 0; i < 8; i++) fill.contents(kit.cellAt.invoke(drive[n], i), sums);
            for (int i = 0; i < 256; i++) {
                require(sums[i] == PortProbe.QUANTITY - (i % 32 == 0 ? debits[n] : 0), "stocking balance");
            }
            for (int i = 0; i < 16; ++i) require(key(config.invoke(hatches[n], i)) == kind(i), "changed slot filter");
            double now = (Double) get(power[n], "getAECurrentPower");
            require(now > 0 && now < 16000000, "invalid stocking charge");
            if (n > 0) powers.append(',');
            powers.append(now);
            calls += requests[n];
            used += 8 * debits[n];
        }
        System.out.println("NutStock tick=" + tick + " id=" + machine.id + " buses=16 calls=" + calls
                + " debited=" + used + " power=" + powers);
    }
}
