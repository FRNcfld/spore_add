package com.frnc.spore_add.fluid;

import com.frnc.spore_add.SporeAdd;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

/**
 * 本 mod 的流体<b>行为标签</b>。
 *
 * <p>这三个标签定义在 {@code data/spore_add/tags/fluids/} 下，同时收静置与流动两条：
 * <ul>
 *   <li>{@link #COOLANT} —— 接触时像细雪一样失温，并叠冻伤（封顶 {@code coolant.frostbiteCap}）；</li>
 *   <li>{@link #LIQUID_COLD} —— 接触时失温并叠<b>无上限</b>冻伤；</li>
 *   <li>{@link #HIGH_ENERGY_FUEL} —— 接触时累积 Spore 的「可燃」。</li>
 * </ul>
 *
 * <p><b>它们不只是给外部引用的名字，而是真正的行为开关</b>：{@code FluidContactMixin} 在
 * {@code BlockStateBase#entityInside} 上按标签施加效果。所以任何流体——包括别的模组注册的——
 * 只要把自己的静置与流动两条都加进对应标签，就会得到同样的接触效果。
 *
 * <p>刻意只覆盖<b>接触效果</b>。液态寒冷的<em>范围寒冷、冰扩散、放置冻结</em>仍然由
 * {@code LiquidColdBlock} 自己的方块刻驱动，不随标签生效；岩浆反应也仍然按 {@code FluidType}
 * 注册（见 {@code ModFluidInteractions}）。这两类机制要么依赖方块身份，要么依赖来源的周期驱动，
 * 标签本身提供不了。
 *
 * <p>一个流体同时属于多个标签时：{@code LIQUID_COLD} 优先于 {@code COOLANT}（取无上限那个），
 * 而 {@code HIGH_ENERGY_FUEL} 与前两者独立，可以叠加。
 */
public final class ModFluidTags {

    /** 冷却液：接触冻结 + 封顶冻伤。 */
    public static final TagKey<Fluid> COOLANT = tag("coolant");

    /** 液态寒冷：接触冻结 + 无上限冻伤（范围/冰扩散不随标签生效）。 */
    public static final TagKey<Fluid> LIQUID_COLD = tag("liquid_cold");

    /** 高能燃料：接触累积「可燃」。 */
    public static final TagKey<Fluid> HIGH_ENERGY_FUEL = tag("high_energy_fuel");

    private ModFluidTags() {
    }

    private static TagKey<Fluid> tag(String name) {
        return TagKey.create(Registries.FLUID, SporeAdd.id(name));
    }
}
