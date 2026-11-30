package com.frnc.spore_add.mixin;

import com.frnc.spore_add.SporeAddPlayerConfig;
import com.frnc.spore_add.effect.ColdEffects;
import com.frnc.spore_add.effect.FrostbiteLevels;
import com.frnc.spore_add.effect.IgnitableContact;
import com.frnc.spore_add.fluid.ModFluidTags;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 三种流体的<b>接触效果</b>统一按标签施加。
 *
 * <h2>为什么注入 {@code BlockStateBase#entityInside}</h2>
 * {@code Entity#checkInsideBlocks} 每 tick 对实体包围盒里的每个方块调用
 * {@code blockState.entityInside(...)}，而 {@code BlockStateBase#entityInside} 是那个调用的入口：
 * 它在内部再转给 {@code block#entityInside}。所以注入这里有两个好处：
 * <ul>
 *   <li><b>与方块类解耦</b>：外部流体只要方块走正常路径就一定能被看到，不要求它继承哪个方块类；</li>
 *   <li><b>不会漏掉覆写</b>：即使某个方块覆写了 {@code entityInside}，入口这一层仍然先被我们经过。</li>
 * </ul>
 * 这正是把「哪个方块有哪种效果」从方块类搬到流体标签上所需要的。
 *
 * <h2>为什么读 {@code level.getFluidState(pos)}</h2>
 * 方块状态的 {@code getFluidState()} 只覆盖流体方块；含水方块（水槽等）也带流体状态。
 * 直接在位置上取流体状态，两种都能拿到，判断也统一。
 *
 * <h2>只做接触效果</h2>
 * 范围寒冷/冰扩散需要「周期性地处理某个源头」，标签本身提供不了时钟，所以仍然留在
 * {@code LiquidColdBlock} 里；岩浆反应也仍然按 {@code FluidType} 注册。本 mixin 只复刻
 * 原来三个方块 {@code entityInside} 里那几行。
 *
 * <h2>热路径</h2>
 * 这个回调对实体包围盒里的每个方块、每 tick 都会走一次。所以三个早退（客户端、非生物、
 * 流体为空）必须放在最前面；真正做事的分支只在踩进对应标签流体时才会进入。
 * 同 tick 的重复调用由下游兜底：{@code FrostbiteLevels} 限制每秒一层、
 * {@code BuffLevels#touchFuel} 做同 tick 去重。
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class FluidContactMixin {

    @Inject(method = "entityInside", at = @At("HEAD"))
    private void sporeAdd$applyFluidContact(Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (level.isClientSide()) {
            return;
        }
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        FluidState fluid = level.getFluidState(pos);
        if (fluid.isEmpty()) {
            return;
        }

        if (fluid.is(ModFluidTags.LIQUID_COLD)) {
            // 液态寒冷优先：同时属于 coolant 时取无上限那一档
            ColdEffects.chill(living, FrostbiteLevels.UNLIMITED);
        } else if (fluid.is(ModFluidTags.COOLANT)) {
            ColdEffects.chill(living, SporeAddPlayerConfig.coolantFrostbiteCap());
        }
        if (fluid.is(ModFluidTags.HIGH_ENERGY_FUEL)) {
            IgnitableContact.apply(living);
        }
    }
}
