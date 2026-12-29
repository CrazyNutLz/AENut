import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipFile;
import static org.objectweb.asm.Opcodes.*;

/** Preserve AE's real stack identity/value algorithms. Replace game-backed
 * constructors and omit unrelated client, rendering and packet routines. */
public final class Projection {
    static final String P = "appeng/util/item/";
    static ClassNode load(ZipFile z, String name) throws Exception {
        ClassNode c = new ClassNode();
        new ClassReader(z.getInputStream(z.getEntry((name.startsWith("api/") ? "appeng/" : P) + name + ".class"))).accept(c, 0);
        return c;
    }
    static void write(ClassNode c) throws Exception {
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        c.accept(w);
        Path file = Path.of(c.name + ".class");
        Files.createDirectories(file.getParent());
        Files.write(file, w.toByteArray());
    }
    static MethodVisitor ctor(ClassNode c, String desc) {
        MethodVisitor m = c.visitMethod(ACC_PUBLIC, "<init>", desc, null, null);
        m.visitCode();
        m.visitVarInsn(ALOAD, 0);
        m.visitMethodInsn(INVOKESPECIAL, c.superName, "<init>", "()V", false);
        return m;
    }
    static void finish(MethodVisitor m) {
        m.visitInsn(RETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
    }
    static void keep(ClassNode c, String... methods) {
        Set<String> names = Set.of(methods);
        c.methods.removeIf(m -> !names.contains(m.name));
    }
    public static void main(String[] args) throws Exception {
        try (ZipFile z = new ZipFile(args[0])) {
            for (String s : new String[]{"net/minecraft/nbt/NBTBase", "net/minecraft/nbt/NBTTagCompound", "net/minecraft/item/Item",
                    "net/minecraft/item/ItemStack", P + "AESharedNBT"}) {
                ClassNode type = new ClassNode();
                type.visit(V1_8, ACC_PUBLIC, s, null, s.endsWith("SharedNBT")
                        ? "net/minecraft/nbt/NBTTagCompound" : s.endsWith("TagCompound") ? "net/minecraft/nbt/NBTBase" : "java/lang/Object", null);
                finish(ctor(type, "()V"));
                write(type);
            }
            ClassNode api = load(z, "api/storage/data/IAEStack");
            api.methods.removeIf(m -> Set.of("getChatComponent", "writeToNBTGeneric", "toNBTGeneric",
                    "getItemStackForNEI").contains(m.name));
            write(api);
            ClassNode raw = load(z, "HashBasedItemList");
            ClassNode original = new ClassNode();
            raw.accept(new ClassRemapper(original, new SimpleRemapper(raw.name, P + "ControlList")));
            write(original);
            ClassNode stack = load(z, "AEStack");
            keep(stack, "<init>", "getStackSize", "setStackSize", "incStackSize", "decStackSize", "isCraftable",
                    "setCraftable", "getCountRequestable", "setCountRequestable", "getCountRequestableCrafts",
                    "setCountRequestableCrafts", "getUsedPercent", "setUsedPercent", "reset", "isMeaningful");
            write(stack);
            ClassNode def = load(z, "AEItemDef");
            keep(def, "getItemID", "getDisplayDamage", "equals", "getItem", "getDamageValue", "getTagCompound", "getMyHash");
            MethodVisitor m = ctor(def, "(II)V");
            for (int i = 1; i <= 2; ++i) {
                m.visitVarInsn(ALOAD, 0);
                m.visitVarInsn(ILOAD, i);
                m.visitFieldInsn(PUTFIELD, def.name, i == 1 ? "damageValue" : "myHash", "I");
            }
            finish(m);
            write(def);
            ClassNode item = load(z, "AEItemStack");
            keep(item, "compareTo", "<init>", "copy", "add", "equals", "hashCode", "getDefinition", "setDefinition");
            item.methods.removeIf(k -> k.name.equals("<init>") && !k.desc.equals("(L" + item.name + ";)V"));
            m = ctor(item, "(II)V");
            m.visitVarInsn(ALOAD, 0);
            m.visitTypeInsn(NEW, def.name);
            m.visitInsn(DUP);
            m.visitVarInsn(ILOAD, 1);
            m.visitVarInsn(ILOAD, 2);
            m.visitMethodInsn(INVOKESPECIAL, def.name, "<init>", "(II)V", false);
            m.visitFieldInsn(PUTFIELD, item.name, "def", "L" + def.name + ";");
            finish(m);
            write(item);
        }
    }
}
