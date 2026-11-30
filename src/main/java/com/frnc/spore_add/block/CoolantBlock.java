package com.frnc.spore_add.block;

import java.util.function.Supplier;

import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * 冷却液的流体方块。
 *
 * <p><b>接触效果不在这里</b>：生物泡在里面会像陷在细雪里一样失温、并逐秒累积冻伤
 * （封顶 {@code coolant.frostbiteCap}，默认 10）——这条行为现在由 {@code FluidContactMixin}
 * 在 {@code BlockStateBase#entityInside} 上按 {@code #spore_add:coolant} 标签统一施加。
 * 于是任何加入该标签的流体都会得到同样的接触效果，而不必继承这个方块类。
 *
 * <p>「像细雪」具体靠 {@code setIsInPowderSnow(true)}：冻结计时、减速、冻伤伤害全部由原版
 * {@code Entity#baseTick} / {@code LivingEntity#aiStep} 自动处理，详见 {@code ColdEffects}。
 *
 * <p>本类保留下来只为注册与文档；标签与具体行为的关系见 {@code ModFluidTags}。
 */
public class CoolantBlock extends LiquidBlock {

    public CoolantBlock(Supplier<? extends FlowingFluid> fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }
}
