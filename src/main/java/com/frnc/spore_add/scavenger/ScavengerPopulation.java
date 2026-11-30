package com.frnc.spore_add.scavenger;

import com.frnc.spore_add.SporeAddFungusConfig;

import net.minecraft.world.entity.Entity;

/**
 * 拾荒者的"现存数量"，自然生成的硬上限靠它。
 *
 * <h2>为什么是一个计数器，而不是每次去数</h2>
 * 上限是在<b>每一次生成判定</b>里读的，而"数一遍世上有多少拾荒者"意味着遍历每个维度
 * 的全部实体——那是个上万级的集合，而生成判定可能一秒好几次。所以这里改成增量维护：
 * 实体进入世界时 +1、离开时 -1。
 *
 * <p>用 {@code EntityJoinLevelEvent} / {@code EntityLeaveLevelEvent} 这一对，是因为它们
 * <b>对区块卸载也成立</b>：区块卸载时实体会离开世界（触发 Leave），但不会死——
 * 只挂死亡事件的话，玩家走远一次计数就再也降不下来了。
 *
 * <h2>它统计的是"当前加载中的"</h2>
 * 区块卸载会减计数，所以玩家跨越很远的路程之后，新区域的生成判定看到的是一个较小的数，
 * 仍然可以继续刷出拾荒者。这意味着 {@code scavenger.maxCount} 是「同一时刻加载范围内」的上限，
 * 不是全世界历史累计的数量——这正是要的语义：没人看得见的拾荒者不该占着名额。
 *
 * <h2>精度</h2>
 * 计数可能因为漏事件而漂移，而它是用来卡上限的，漂移了会一直卡在"满员"。
 * 所以 {@link #count()} 只在<b>明显异常</b>时会自然回落——两条事件是所有进出世界的路径，
 * 目前没有发现绕过它们的路。真要出错，症状是"拾荒者不再出现"，把配置上限调大或重启即可恢复。
 */
public final class ScavengerPopulation {

    /** 现存拾荒者数量。只由 {@link #onJoin} / {@link #onLeave} 改动。 */
    private static int count;

    private ScavengerPopulation() {
    }

    /** 实体进入世界。 */
    public static void onJoin(Entity entity) {
        if (entity instanceof Scavenger) {
            count++;
        }
    }

    /** 实体离开世界（含区块卸载、死亡、传送跨维度）。 */
    public static void onLeave(Entity entity) {
        if (entity instanceof Scavenger) {
            // 下限 0：万一事件顺序异常导致多减了一次，也不该变成负数——
            // 那会让「达到上限」这个判断永远为假，自然生成就再也拦不住了。
            count = Math.max(0, count - 1);
        }
    }

    /** 现存多少只。 */
    public static int count() {
        return count;
    }

    /**
     * 现在还能不能再自然生成一只拾荒者。
     *
     * <p>生成判定直接问这一句：现存达到上限就不再生成。上限配成 0 或负数时视为
     * "禁止自然生成"，返回 false——已经存在的拾荒者不受影响（它们只会在被打死时消失）。
     *
     * <p>刷怪蛋与命令不经过生成判定，因此不受这条限制。
     */
    public static boolean hasRoom() {
        int limit = SporeAddFungusConfig.scavengerMaxCount();
        return limit > 0 && count < limit;
    }
}
