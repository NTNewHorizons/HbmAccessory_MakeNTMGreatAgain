package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

/**
 * 耐摔合金全套的「绕过伤害管线」补丁：在血量 / 死亡方法的入口下闸。
 *
 * <h2>补的是哪三个方法</h2>
 * <ul>
 *   <li>{@code EntityLivingBase.setHealth(float)} —— 别的模组直接改血量秒杀
 *       （HBM 的 digamma 处决就是 {@code setHealth(0)} + {@code onDeath(...)}）；</li>
 *   <li>{@code EntityLivingBase.onDeath(DamageSource)} —— 不走伤害管线的直接处决；</li>
 *   <li>{@code Entity.setDead()} —— /kill 与各种强制移除。</li>
 * </ul>
 * Forge 的免伤事件只覆盖 {@code attackEntityFrom → damageEntity}，上面这三条
 * 全在事件链之外，所以只能在字节码层拦。
 *
 * <h2>定位方式（跨环境设计）</h2>
 * 与 {@link BedrockOreGuardTransformer} 同一套思路：<b>不写死方法名</b>。
 * 1.7.10 的 MC 方法名在 dev（srg / mcp）与生产（notch）下不同，写死名字会让补丁
 * 在某一侧静默失效。这里只按「方法形态」定位：
 * <ul>
 *   <li>setHealth：实例方法、void、恰好一个 float 参数；</li>
 *   <li>onDeath：实例方法、void、恰好一个对象参数，且<b>方法体里读 {@code isDead} 字段</b>
 *       —— 这是 onDeath 的可靠特征（{@code if(!this.isDead) ...}），
 *       用来把同形态的其它单参方法排除掉；</li>
 *   <li>setDead：实例方法、void、无参，且<b>方法体里写 {@code isDead} 字段</b>。</li>
 * </ul>
 * 字段名 {@code isDead} 是 MC 字段，混淆后名字会变，所以同时接受 dev 名与
 * notch 名两种候选，命中任一即可；两种都不命中就跳过该方法（宁可不补，不能补错）。
 *
 * <p>类内不 import 任何 net.minecraft / com.hbm 类型：coremod 由系统类加载器加载，
 * 引用 MC 类会导致重复加载。判定全部交给
 * {@code HelicopterGuardHook}，参数用 Object 传。</p>
 */
public class HelicopterGuardTransformer implements IClassTransformer {

    private static final String LIVING = "net.minecraft.entity.EntityLivingBase";
    private static final String ENTITY = "net.minecraft.entity.Entity";
    private static final String PLAYER = "net.minecraft.entity.player.EntityPlayer";
    private static final String PLAYER_MP = "net.minecraft.entity.player.EntityPlayerMP";
    private static final String NET_HANDLER = "net.minecraft.network.NetHandlerPlayServer";
    private static final String HOOK = "com/makentmgreatagain/hook/HelicopterGuardHook";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || transformedName == null) return basicClass;
        boolean living = transformedName.equals(LIVING) || "sv".equals(name);
        boolean entity = transformedName.equals(ENTITY) || "sa".equals(name);
        boolean player = transformedName.equals(PLAYER) || "yz".equals(name);
        boolean playerMp = transformedName.equals(PLAYER_MP) || "mw".equals(name);
        boolean net = transformedName.equals(NET_HANDLER) || "nh".equals(name);
        if (!living && !entity && !player && !playerMp && !net) return basicClass;

        try {
            return patch(basicClass, living, entity, player, playerMp, net);
        } catch (Throwable t) {
            // 兜底：换了 MC 版本 / 映射对不上时放弃补丁，返回原字节码，
            // 而不是让异常冒到 LaunchWrapper 导致启动崩溃。
            System.out.println("[MakeNTMGreatAgain] 耐摔合金守卫补丁跳过（与本版本字节码不匹配）: " + transformedName);
            t.printStackTrace();
            return basicClass;
        }
    }

    private byte[] patch(byte[] bytes, boolean living, boolean entity, boolean player, boolean playerMp, boolean net) {
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);

        boolean notch = isNotchClass(node.name, living, entity, player, playerMp, net);

        int count = 0;
        for (MethodNode m : node.methods) {
            if ((m.access & Opcodes.ACC_STATIC) != 0) continue;
            if ((m.access & Opcodes.ACC_ABSTRACT) != 0) continue;
            if (Type.getReturnType(m.desc).getSort() != Type.VOID) continue;

            Type[] args = Type.getArgumentTypes(m.desc);

            if (living) {
                // setHealth(float)：MC 1.7.10 通过 DataWatcher 槽 6 写入血量（sv/g (F)V）
                if (args.length == 1 && args[0].getSort() == Type.FLOAT
                        && matchesSetHealth(m, notch)) {
                    insertSetHealthGuard(node, m);
                    count++;
                    continue;
                }
                // onDeath(DamageSource)：sv/a (Lro;)V，方法体调用 ForgeHooks.onLivingDeath
                if (args.length == 1 && args[0].getSort() == Type.OBJECT
                        && matchesOnDeath(m, notch)) {
                    insertDeathGuard(node, m);
                    count++;
                }
            } else if (entity) {
                // setDead()：sa/B ()V，写入 Entity.isDead（sa/K:Z）
                if (args.length == 0 && matchesSetDead(m, notch) && touchesIsDead(m, true, notch)) {
                    insertSetDeadGuard(node, m);
                    count++;
                }
            } else if (player) {
                // setCurrentItemOrArmor(int, ItemStack)：yz/c (ILadd;)V，写护甲数组
                if (args.length == 2 && args[0].getSort() == Type.INT
                        && args[1].getSort() == Type.OBJECT
                        && matchesSetCurrentItemOrArmor(m, notch)
                        && touchesArmorArray(m, notch)) {
                    insertArmorGuard(node, m);
                    count++;
                    continue;
                }
                // EntityPlayer.onDeath(DamageSource)：早于 ForgeHooks.onLivingDeath 下闸
                if (args.length == 1 && args[0].getSort() == Type.OBJECT
                        && matchesOnDeath(m, notch)) {
                    insertDeathGuard(node, m);
                    count++;
                    continue;
                }
                // EntityPlayer.setDead()：防止拦住 Entity.setDead 后仍误关玩家容器
                if (args.length == 0 && matchesSetDead(m, notch)) {
                    insertSetDeadGuard(node, m);
                    count++;
                }
            } else if (playerMp) {
                // EntityPlayerMP.onDeath(DamageSource) 不调用 super.onDeath，必须单独下闸
                if (args.length == 1 && args[0].getSort() == Type.OBJECT
                        && matchesOnDeath(m, notch)) {
                    insertDeathGuard(node, m);
                    count++;
                }
            } else {
                // 服务端网络类 NetHandlerPlayServer：两个目标形态不同，分别定位
                // kickPlayerFromServer(String)：nh/c (Ljava/lang/String;)V + 引用 S40PacketDisconnect (gs)
                if (args.length == 1 && args[0].getSort() == Type.OBJECT
                        && args[0].getClassName().equals("java.lang.String")
                        && matchesKickMethod(m, notch)
                        && referencesDisconnectPacket(m, notch)) {
                    if (insertKickGuard(node, m, notch)) count++;
                    continue;
                }
                // processClickWindow(C0EPacketClickWindow)：nh/a (Lix;)V + 调用 Container.slotClick (zs/a)
                if (args.length == 1 && args[0].getSort() == Type.OBJECT
                        && matchesClickWindow(m, notch)
                        && callsSlotClick(m, notch)) {
                    wrapSelfArmorEdit(m);
                    count++;
                }
            }
        }

        if (count == 0) {
            System.out.println("[MakeNTMGreatAgain] 警告: "
                    + (living ? LIVING : entity ? ENTITY : player ? PLAYER : playerMp ? PLAYER_MP : NET_HANDLER)
                    + " 未找到可下闸的方法，耐摔合金的对应防护不生效");
            return bytes;
        }
        System.out.println("[MakeNTMGreatAgain] 耐摔合金守卫已加装 " + count + " 处（"
                + (living ? "EntityLivingBase.setHealth / onDeath"
                : entity ? "Entity.setDead"
                : player ? "EntityPlayer.护甲槽写入 / onDeath / setDead"
                : playerMp ? "EntityPlayerMP.onDeath"
                : "NetHandlerPlayServer.踢出 / 自身脱甲标记") + "）");

        // 只用 COMPUTE_MAXS：COMPUTE_FRAMES 会调 getCommonSuperClass 触发类加载，
        // 在 coremod 阶段（MC 类还没进 LaunchWrapper）会直接 NoClassDefFoundError 崩启动。
        // 插入的是「入口判断 + 裸 RETURN」，跳转目标帧与方法入口帧一致，
        // 手动补 F_SAME 即可，不需要重算全方法的帧。
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean isNotchClass(String internalName, boolean living, boolean entity,
            boolean player, boolean playerMp, boolean net) {
        if (living) return "sv".equals(internalName);
        if (entity) return "sa".equals(internalName);
        if (player) return "yz".equals(internalName);
        if (playerMp) return "mw".equals(internalName);
        if (net) return "nh".equals(internalName);
        return false;
    }

    /**
     * 定位 {@code EntityLivingBase.setHealth(float)}：
     * MC 1.7.10 中血量存放在 {@code DataWatcher} 槽位 6（通过 {@code BIPUSH 6} 与 {@code Float.valueOf} 写入），
     * 并非类字段；同时核对方法名（Notch {@code g} / SRG {@code func_70606_j} / MCP {@code setHealth}）与方法体特征。
     */
    private static boolean matchesSetHealth(MethodNode m, boolean notch) {
        if (notch) {
            if (!"g".equals(m.name)) return false;
        } else {
            if (!"setHealth".equals(m.name) && !"func_70606_j".equals(m.name)) return false;
        }
        boolean sawSlot6 = false;
        boolean sawFloatBox = false;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.BIPUSH && insn instanceof IntInsnNode
                    && ((IntInsnNode) insn).operand == 6) {
                sawSlot6 = true;
            } else if (insn.getOpcode() == Opcodes.INVOKESTATIC && insn instanceof MethodInsnNode) {
                MethodInsnNode mi = (MethodInsnNode) insn;
                if ("java/lang/Float".equals(mi.owner) && "valueOf".equals(mi.name)
                        && "(F)Ljava/lang/Float;".equals(mi.desc)) {
                    sawFloatBox = true;
                }
            }
        }
        return sawSlot6 && sawFloatBox;
    }

    /** 定位 {@code onDeath(DamageSource)}：兼容 MCP / SRG / Notch，并验证调用 {@code ForgeHooks.onLivingDeath}。 */
    private static boolean matchesOnDeath(MethodNode m, boolean notch) {
        if (notch) {
            if (!"a".equals(m.name) || !"(Lro;)V".equals(m.desc)) return false;
        } else {
            if ((!"onDeath".equals(m.name) && !"func_70645_a".equals(m.name))
                    || !"(Lnet/minecraft/util/DamageSource;)V".equals(m.desc)) {
                return false;
            }
        }
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.INVOKESTATIC && insn instanceof MethodInsnNode) {
                MethodInsnNode mi = (MethodInsnNode) insn;
                if ("net/minecraftforge/common/ForgeHooks".equals(mi.owner)
                        && "onLivingDeath".equals(mi.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 定位 {@code setDead()}（Notch {@code B} / SRG {@code func_70106_y} / MCP {@code setDead}）。 */
    private static boolean matchesSetDead(MethodNode m, boolean notch) {
        return notch ? "B".equals(m.name)
                : ("setDead".equals(m.name) || "func_70106_y".equals(m.name));
    }

    /**
     * 方法体里有没有对 {@code Entity.isDead} 字段的访问（Notch {@code K} / SRG {@code field_70128_L} / MCP {@code isDead}）。
     */
    private static boolean touchesIsDead(MethodNode m, boolean write, boolean notch) {
        int opcode = write ? Opcodes.PUTFIELD : Opcodes.GETFIELD;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != opcode) continue;
            FieldInsnNode f = (FieldInsnNode) insn;
            if (!"Z".equals(f.desc)) continue;
            if (notch) {
                if ("K".equals(f.name)) return true;
            } else {
                if ("isDead".equals(f.name) || "field_70128_L".equals(f.name)) return true;
            }
        }
        return false;
    }

    /** setHealth 入口：if (!HelicopterGuardHook.allowSetHealth(this, newHealth)) return; */
    private static void insertSetHealthGuard(ClassNode node, MethodNode m) {
        InsnList ins = new InsnList();
        ins.add(new VarInsnNode(Opcodes.ALOAD, 0));                  // this
        ins.add(new VarInsnNode(Opcodes.FLOAD, 1));                  // 新血量
        ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "allowSetHealth", "(Ljava/lang/Object;F)Z", false));
        addSkipReturn(node, m, ins);
    }

    /** onDeath 入口：if (!HelicopterGuardHook.allowDeath(this, source)) return; */
    private static void insertDeathGuard(ClassNode node, MethodNode m) {
        InsnList ins = new InsnList();
        ins.add(new VarInsnNode(Opcodes.ALOAD, 0));                  // this
        ins.add(new VarInsnNode(Opcodes.ALOAD, 1));                  // DamageSource
        ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "allowDeath", "(Ljava/lang/Object;Ljava/lang/Object;)Z", false));
        addSkipReturn(node, m, ins);
    }

    /** setDead 入口：if (!HelicopterGuardHook.allowSetDead(this)) return; */
    private static void insertSetDeadGuard(ClassNode node, MethodNode m) {
        InsnList ins = new InsnList();
        ins.add(new VarInsnNode(Opcodes.ALOAD, 0));                  // this
        ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "allowSetDead", "(Ljava/lang/Object;)Z", false));
        addSkipReturn(node, m, ins);
    }

    // ---------------- 护甲槽写入 / 防踢出 / 自身脱甲临界区 ----------------

    private static boolean matchesSetCurrentItemOrArmor(MethodNode m, boolean notch) {
        if (notch) {
            return "c".equals(m.name) && "(ILadd;)V".equals(m.desc);
        }
        return ("setCurrentItemOrArmor".equals(m.name) || "func_70062_b".equals(m.name))
                && "(ILnet/minecraft/item/ItemStack;)V".equals(m.desc);
    }

    /**
     * 方法体里有没有写护甲数组（AASTORE 到 armorInventory）——
     * {@code setCurrentItemOrArmor} 的可靠特征，把同形态的其它双参方法排除掉。
     */
    private static boolean touchesArmorArray(MethodNode m, boolean notch) {
        boolean sawArrayStore = false;
        boolean sawArmorField = false;
        String stackArrDesc = notch ? "[Ladd;" : "[Lnet/minecraft/item/ItemStack;";
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.AASTORE) sawArrayStore = true;
            if (insn.getOpcode() == Opcodes.GETFIELD) {
                FieldInsnNode f = (FieldInsnNode) insn;
                if (!stackArrDesc.equals(f.desc)) continue;
                if (notch) {
                    if ("b".equals(f.name)) sawArmorField = true;
                } else {
                    if ("armorInventory".equals(f.name) || "field_70460_b".equals(f.name)) sawArmorField = true;
                }
            }
        }
        return sawArrayStore && sawArmorField;
    }

    private static boolean matchesKickMethod(MethodNode m, boolean notch) {
        return notch ? "c".equals(m.name)
                : ("kickPlayerFromServer".equals(m.name) || "func_147360_c".equals(m.name));
    }

    /**
     * 方法体里有没有引用断连包 {@code S40PacketDisconnect}（Notch 为 {@code gs}）——
     * {@code kickPlayerFromServer} 的可靠特征。
     */
    private static boolean referencesDisconnectPacket(MethodNode m, boolean notch) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.NEW && insn instanceof TypeInsnNode) {
                String desc = ((TypeInsnNode) insn).desc;
                if (notch ? "gs".equals(desc) : desc.endsWith("S40PacketDisconnect")) return true;
            } else if (insn.getOpcode() == Opcodes.INVOKESPECIAL && insn instanceof MethodInsnNode) {
                String owner = ((MethodInsnNode) insn).owner;
                if (notch ? "gs".equals(owner) : owner.endsWith("S40PacketDisconnect")) return true;
            }
        }
        return false;
    }

    private static boolean matchesClickWindow(MethodNode m, boolean notch) {
        if (notch) {
            return "a".equals(m.name) && "(Lix;)V".equals(m.desc);
        }
        return "processClickWindow".equals(m.name) || "func_147351_a".equals(m.name);
    }

    /**
     * 方法体里有没有调 {@code Container.slotClick}（Notch {@code zs/a (IIILyz;)Ladd;}，SRG {@code func_75144_a}，MCP {@code slotClick}）。
     */
    private static boolean callsSlotClick(MethodNode m, boolean notch) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode mi = (MethodInsnNode) insn;
            if (notch) {
                if ("zs".equals(mi.owner) && "a".equals(mi.name) && "(IIILyz;)Ladd;".equals(mi.desc)) return true;
            } else {
                if ("slotClick".equals(mi.name) || "func_75144_a".equals(mi.name)) return true;
            }
        }
        return false;
    }

    // ---------------- 新增目标的插桩 ----------------

    /** setCurrentItemOrArmor 入口：if (!allowArmorSlotWrite(this, slot)) return; */
    private static void insertArmorGuard(ClassNode node, MethodNode m) {
        InsnList ins = new InsnList();
        ins.add(new VarInsnNode(Opcodes.ALOAD, 0));                  // this
        ins.add(new VarInsnNode(Opcodes.ILOAD, 1));                  // 槽号
        ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "allowArmorSlotWrite", "(Ljava/lang/Object;I)Z", false));
        addSkipReturn(node, m, ins);
    }

    /**
     * kickPlayerFromServer 入口：if (!allowKick(this.&lt;玩家字段&gt;)) return;
     *
     * <p>{@code kickPlayerFromServer} 自身字节码里并不读 {@code this.playerEntity}（而是由匿名回调类读），
     * 因此必须从 {@link ClassNode#fields} 按字段类型查找 {@code EntityPlayerMP} 字段（Notch {@code Lmw;}，
     * MCP/SRG {@code Lnet/minecraft/entity/player/EntityPlayerMP;}）。</p>
     */
    private static boolean insertKickGuard(ClassNode node, MethodNode m, boolean notch) {
        FieldNode playerField = findPlayerField(node, notch);
        if (playerField == null) return false;

        InsnList ins = new InsnList();
        ins.add(new VarInsnNode(Opcodes.ALOAD, 0));                  // this (NetHandlerPlayServer)
        ins.add(new FieldInsnNode(Opcodes.GETFIELD,
                node.name, playerField.name, playerField.desc));
        ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "allowKick", "(Ljava/lang/Object;)Z", false));
        addSkipReturn(node, m, ins);
        return true;
    }

    /** 从 {@code NetHandlerPlayServer} 的类字段表找出类型为 {@code EntityPlayerMP} 的字段。 */
    private static FieldNode findPlayerField(ClassNode node, boolean notch) {
        String expectedDesc = notch ? "Lmw;" : "Lnet/minecraft/entity/player/EntityPlayerMP;";
        if (node.fields == null) return null;
        for (FieldNode f : node.fields) {
            if ((f.access & Opcodes.ACC_STATIC) != 0) continue;
            if (expectedDesc.equals(f.desc)) return f;
        }
        return null;
    }

    /**
     * 给 processClickWindow 包上「玩家自己操作护甲」临界区：
     * 入口 beginSelfArmorEdit()，所有 RETURN 前 endSelfArmorEdit()。
     *
     * <p>为什么不用 try/finally：ASM 手工织异常表容易出错，而本方法只要保证
     * 「正常返回路径都清标记」即可——抛异常时 ThreadLocal 会随包处理线程复用，
     * 所以在入口先无条件清一次，避免上一次的残留标记泄漏到下一次调用。</p>
     */
    private static void wrapSelfArmorEdit(MethodNode m) {
        // 入口：先清残留，再置位
        InsnList head = new InsnList();
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "endSelfArmorEdit", "()V", false));
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                "beginSelfArmorEdit", "()V", false));
        m.instructions.insert(head);

        // 每个 RETURN 前清标记（正常返回路径全覆盖）
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.RETURN) continue;
            InsnList tail = new InsnList();
            tail.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                    "endSelfArmorEdit", "()V", false));
            m.instructions.insertBefore(insn, tail);
        }
    }

    private static boolean hasLeadingFrame(AbstractInsnNode start) {
        for (AbstractInsnNode n = start; n != null; n = n.getNext()) {
            if (n instanceof LabelNode || n instanceof LineNumberNode) continue;
            return n instanceof FrameNode;
        }
        return false;
    }

    /**
     * 把「闸门不放行就裸 RETURN」插到方法最前面。
     *
     * <p>目标方法都是 void，直接 RETURN 等于「这次调用什么都没发生」。
     * 必须用 IFNE：放行（非 0）才跳过 RETURN 继续执行原逻辑；写成 IFEQ 会把判据反掉。</p>
     */
    private static void addSkipReturn(ClassNode node, MethodNode m, InsnList ins) {
        AbstractInsnNode origFirst = m.instructions.getFirst();
        if (origFirst == null) return;

        LabelNode cont = new LabelNode();
        ins.add(new JumpInsnNode(Opcodes.IFNE, cont));
        ins.add(new InsnNode(Opcodes.RETURN));
        ins.add(cont);
        // 跳转目标帧 = 方法入口帧（局部变量未变、栈为空）。
        // 没用 COMPUTE_FRAMES，这一帧必须手动补，否则生产环境 VerifyError；若原始首条指令已有帧则不重复插入。
        if ((node.version & 0xFFFF) >= Opcodes.V1_6 && !hasLeadingFrame(origFirst)) {
            ins.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        }

        m.instructions.insert(ins);
    }
}