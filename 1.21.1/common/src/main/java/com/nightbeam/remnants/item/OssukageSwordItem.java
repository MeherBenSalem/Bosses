package com.nightbeam.remnants.item;

import com.nightbeam.remnants.init.ModItems;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class OssukageSwordItem extends SwordItem {
	public OssukageSwordItem() {
		super(new Tier() {
			public int getUses() {
				return 0;
			}

			public float getSpeed() {
				return 15f;
			}

			public float getAttackDamageBonus() {
				return 8f;
			}

			public TagKey<Block> getIncorrectBlocksForDrops() {
				return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
			}

			public int getEnchantmentValue() {
				return 2;
			}

			public Ingredient getRepairIngredient() {
				return Ingredient.of(new ItemStack(ModItems.GRAVE_IRON.get()));
			}
		}, new Item.Properties().fireResistant()
				// A tier with 0 uses still gives the sword a max damage of 0 on 1.21.1, so its first hit broke it.
				// Unbreakable (tooltip line off: description_10 already says so) makes it take no damage at all.
				.component(net.minecraft.core.component.DataComponents.UNBREAKABLE,
						new net.minecraft.world.item.component.Unbreakable(false))
				.attributes(SwordItem.createAttributes(new Tier() {
			public int getUses() {
				return 0;
			}

			public float getSpeed() {
				return 15f;
			}

			public float getAttackDamageBonus() {
				return 8f;
			}

			public TagKey<Block> getIncorrectBlocksForDrops() {
				return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
			}

			public int getEnchantmentValue() {
				return 2;
			}

			public Ingredient getRepairIngredient() {
				return Ingredient.of(new ItemStack(ModItems.GRAVE_IRON.get()));
			}
		}, 3, -2f)));
	}

	@Override
	public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
			Player player, net.minecraft.world.InteractionHand hand) {
		ItemStack itemstack = player.getItemInHand(hand);
		// Check cooldown to prevent offhand exploit
		if (player.getCooldowns().isOnCooldown(this)) {
			return net.minecraft.world.InteractionResultHolder.fail(itemstack);
		}

		if (!level.isClientSide()) {
			// Execute logic
			com.nightbeam.remnants.procedures.ThrowKunaisProcedureProcedure.execute(player);

			// Play sound
			level.playSound(null, player.blockPosition(),
					net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
							.get(net.minecraft.resources.ResourceLocation.parse("entity.arrow.shoot")),
					net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);

			// Add Cooldown (20 ticks)
			player.getCooldowns().addCooldown(this, 20);
		}

		return net.minecraft.world.InteractionResultHolder.sidedSuccess(itemstack, level.isClientSide());
	}

	@Override
	public boolean hurtEnemy(ItemStack itemstack, LivingEntity entity, LivingEntity sourceentity) {
		boolean retval = super.hurtEnemy(itemstack, entity, sourceentity);
		return retval;
	}

	@Override
	public void appendHoverText(ItemStack itemstack, Item.TooltipContext context, List<Component> list,
			TooltipFlag flag) {
		super.appendHoverText(itemstack, context, list, flag);
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_0"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_1"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_2"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_3"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_4"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_5"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_6"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_7"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_8"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_9"));
		list.add(Component.translatable("item.remnant_bosses.ossukage_sword.description_10"));
	}
}