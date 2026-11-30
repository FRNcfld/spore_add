package com.frnc.spore_add.block;

import java.util.function.Supplier;

import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * 高能燃料的流体方块。
 *
 * <p><b>接触效果不在这里</b>：生物碰到它时累积「可燃」的行为，现在由 {@code FluidContactMixin}
 * 在 {@code BlockStateBase#entityInside} 上按 {@code #spore_add:high_energy_fuel} 标签统一施加。
 * 于是任何加入该标签的流体（包括别的模组的）都会得到同样的行为，而不必继承这个方块类。
 *
 * <p>本类保留下来只为注册与文档；方块属性与另外两种流体共用 {@code ModBlocks#waterLikeBlock()}。
 * 标签与具体行为的关系见 {@code ModFluidTags}。
 */
public class HighEnergyFuelBlock extends LiquidBlock {

    public HighEnergyFuelBlock(Supplier<? extends FlowingFluid> fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }
}
