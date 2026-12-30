package com.tacticalarsenal;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public class TacticalArsenal implements ModInitializer {
    public static final String MOD_ID = "tacticalarsenal";
    public static Item AMMO;
    public static Item SNIPER;
    public static Item AK47;
    public static Item DEAGLE;
    public static Item SMOKE;
    public static Item MOLOTOV;
    public static Item FRAG;

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MOD_ID, path); }
    private static Item register(String name, Item item) { return Registry.register(BuiltInRegistries.ITEM, id(name), item); }

    @Override public void onInitialize() {
        AMMO = register("rifle_round", new Item(new Item.Properties().stacksTo(64)));
        SNIPER = register("sniper_rifle", new GunItem(92.0, 34.0F, 1, 24, 5));
        AK47 = register("ak47", new GunItem(48.0, 8.0F, 3, 5, 30));
        DEAGLE = register("desert_eagle", new GunItem(58.0, 19.0F, 1, 12, 7));
        SMOKE = register("smoke_grenade", new TacticalThrowable(TacticalThrowable.Kind.SMOKE));
        MOLOTOV = register("molotov", new TacticalThrowable(TacticalThrowable.Kind.FIRE));
        FRAG = register("frag_grenade", new TacticalThrowable(TacticalThrowable.Kind.FRAG));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
            Commands.literal("ta_reload").executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                ItemStack held = player.getMainHandItem();
                if (!(held.getItem() instanceof GunItem gun)) {
                    player.displayClientMessage(Component.literal("§cВозьми оружие в основную руку."), true);
                    return 0;
                }
                int spent = held.getDamageValue();
                if (spent <= 0) {
                    player.displayClientMessage(Component.literal("§eМагазин уже полный."), true);
                    return 0;
                }
                int available = player.getInventory().countItem(AMMO);
                int loaded = Math.min(spent, available);
                if (loaded <= 0) {
                    player.displayClientMessage(Component.literal("§cНет патронов для перезарядки."), true);
                    return 0;
                }
                player.getInventory().removeItem(new ItemStack(AMMO, loaded));
                held.setDamageValue(spent - loaded);
                player.displayClientMessage(Component.literal("§aПерезаряжено: " + loaded + " патр."), true);
                player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.PLAYERS, 0.5F, 1.6F);
                return loaded;
            })
        ));
    }

    public static class GunItem extends Item {
        private final double range; private final float damage; private final int burst; private final int cooldown; private final int capacity;
        public GunItem(double range, float damage, int burst, int cooldown, int capacity) {
            super(new Item.Properties().stacksTo(1).durability(capacity + 1).component(DataComponents.DAMAGE, capacity));
            this.range = range; this.damage = damage; this.burst = burst; this.cooldown = cooldown; this.capacity = capacity;
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (stack.getDamageValue() >= capacity) {
                if (!level.isClientSide) player.displayClientMessage(Component.literal("§cМагазин пуст! Нажми R для перезарядки."), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!level.isClientSide) {
                HitResult hit = player.pick(range, 0.0F, false);
                if (hit instanceof EntityHitResult entityHit) {
                    Entity target = entityHit.getEntity();
                    for (int i = 0; i < burst; i++) {
                        if (target instanceof LivingEntity living && living.isAlive()) living.hurt(player.damageSources().playerAttack(player), damage / burst);
                    }
                    level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 0.75F + level.random.nextFloat() * 0.3F);
                } else {
                    level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.45F, 0.8F);
                }
                player.getCooldowns().addCooldown(this, cooldown);
                stack.setDamageValue(Math.min(capacity, stack.getDamageValue() + 1));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.literal("§7Магазин: §f" + (capacity - stack.getDamageValue()) + "/" + capacity));
            tooltip.add(Component.literal("§eR — перезарядка"));
            tooltip.add(Component.literal("§7Дальность: §f" + (int) range + " блоков"));
            if (burst > 1) tooltip.add(Component.literal("§eАвтоматическая очередь"));
            if (range > 80) tooltip.add(Component.literal("§bДальний прицельный выстрел"));
        }
    }

    public static class TacticalThrowable extends Item {
        enum Kind { SMOKE, FIRE, FRAG }
        private final Kind kind;
        TacticalThrowable(Kind kind) { super(new Item.Properties().stacksTo(16)); this.kind = kind; }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide) {
                HitResult hit = player.pick(12.0, 0.0F, false);
                Vec3 pos = hit.getLocation();
                if (kind == Kind.SMOKE) {
                    AreaEffectCloud cloud = new AreaEffectCloud(level, pos.x, pos.y, pos.z);
                    cloud.setOwner(player); cloud.setRadius(4.0F); cloud.setDuration(180); cloud.setWaitTime(0);
                    cloud.setParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE);
                    level.addFreshEntity(cloud);
                    level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.7F);
                } else if (kind == Kind.FIRE) {
                    BlockPos center = BlockPos.containing(pos);
                    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                        BlockPos firePos = center.offset(x, 0, z);
                        if (level.getBlockState(firePos).isAir() && level.getBlockState(firePos.below()).isSolid()) level.setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());
                    }
                    level.playSound(null, center, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
                } else {
                    level.explode(player, pos.x, pos.y, pos.z, 3.2F, Level.ExplosionInteraction.TNT);
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.literal(kind == Kind.SMOKE ? "§7Создаёт дымовую завесу" : kind == Kind.FIRE ? "§cПоджигает область" : "§6Взрыв по месту прицеливания"));
        }
    }
}
