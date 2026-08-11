package com.ehekufa.blockstaff.item;

import com.ehekufa.blockstaff.entity.StaffBlockProjectile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

/**
 * Посох-«мешочек» на один слот.
 *
 * <p>Управление:
 * <ul>
 *     <li>В инвентаре: ПКМ посохом по стаку блоков (или блоком по посоху) — блок
 *         уходит внутрь посоха и пропадает из инвентаря.</li>
 *     <li>В инвентаре: ПКМ по посоху пустой рукой — содержимое возвращается в курсор.</li>
 *     <li>В мире: ПКМ — выстрел блоком. Снаряд летит как снежок ровно 10 блоков
 *         и ставит блок. Содержимое посоха при этом НЕ тратится.</li>
 * </ul>
 */
public class BlockStaffItem extends Item {

    /** Ключ NBT, в котором лежит сохранённый предмет. */
    public static final String TAG_STORED = "StoredItem";

    /** Кулдаун между выстрелами (в тиках). */
    private static final int SHOOT_COOLDOWN = 10;

    /** Максимальный размер «стака» внутри посоха. */
    public static final int MAX_STORED = 64;

    public BlockStaffItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------
    //  Хранилище
    // ------------------------------------------------------------------

    /** Возвращает предмет, лежащий в посохе (или ItemStack.EMPTY). */
    public static ItemStack getStored(ItemStack staff) {
        CompoundTag tag = staff.getTag();
        if (tag == null || !tag.contains(TAG_STORED, CompoundTag.TAG_COMPOUND)) {
            return ItemStack.EMPTY;
        }
        return ItemStack.of(tag.getCompound(TAG_STORED));
    }

    /** Записывает предмет в посох. Пустой стак очищает хранилище. */
    public static void setStored(ItemStack staff, ItemStack stored) {
        CompoundTag tag = staff.getOrCreateTag();
        if (stored.isEmpty()) {
            tag.remove(TAG_STORED);
            if (tag.isEmpty()) {
                staff.setTag(null);
            }
            return;
        }
        CompoundTag storedTag = new CompoundTag();
        stored.save(storedTag);
        tag.put(TAG_STORED, storedTag);
    }

    /** Можно ли класть этот предмет в посох (только то, что ставится блоком). */
    public static boolean isAcceptable(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }

    // ------------------------------------------------------------------
    //  Поведение «мешочка» в инвентаре
    // ------------------------------------------------------------------

    /**
     * ПКМ посохом (он в курсоре) по другому слоту.
     */
    @Override
    public boolean overrideStackedOnOther(ItemStack staff, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
            return false;
        }

        ItemStack target = slot.getItem();
        ItemStack stored = getStored(staff);

        if (target.isEmpty()) {
            // Выкладываем содержимое посоха в пустой слот.
            if (stored.isEmpty()) {
                return false;
            }
            ItemStack inserted = slot.safeInsert(stored.copy());
            if (inserted.isEmpty()) {
                return false;
            }
            stored.shrink(inserted.getCount());
            setStored(staff, stored);
            playRemoveSound(player);
            return true;
        }

        // Забираем предмет из слота внутрь посоха.
        if (!isAcceptable(target)) {
            return false;
        }
        if (!stored.isEmpty() && !ItemStack.isSameItemSameTags(stored, target)) {
            return false;
        }

        int free = MAX_STORED - stored.getCount();
        if (free <= 0) {
            return false;
        }

        ItemStack taken = slot.safeTake(target.getCount(), free, player);
        if (taken.isEmpty()) {
            return false;
        }

        if (stored.isEmpty()) {
            setStored(staff, taken);
        } else {
            stored.grow(taken.getCount());
            setStored(staff, stored);
        }
        playInsertSound(player);
        return true;
    }

    /**
     * ПКМ другим предметом (он в курсоре) по слоту с посохом.
     */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack staff, ItemStack other, Slot slot,
                                            ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
            return false;
        }

        ItemStack stored = getStored(staff);

        if (other.isEmpty()) {
            // Пустой курсор — вынимаем содержимое.
            if (stored.isEmpty()) {
                return false;
            }
            access.set(stored.copy());
            setStored(staff, ItemStack.EMPTY);
            playRemoveSound(player);
            return true;
        }

        if (!isAcceptable(other)) {
            return false;
        }
        if (!stored.isEmpty() && !ItemStack.isSameItemSameTags(stored, other)) {
            return false;
        }

        int free = MAX_STORED - stored.getCount();
        if (free <= 0) {
            return false;
        }

        int moved = Math.min(other.getCount(), free);
        ItemStack taken = other.split(moved);

        if (stored.isEmpty()) {
            setStored(staff, taken);
        } else {
            stored.grow(taken.getCount());
            setStored(staff, stored);
        }
        playInsertSound(player);
        return true;
    }

    // ------------------------------------------------------------------
    //  Выстрел
    // ------------------------------------------------------------------

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack staff = player.getItemInHand(hand);
        ItemStack stored = getStored(staff);

        if (stored.isEmpty() || !(stored.getItem() instanceof BlockItem blockItem)) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.blockstaff.empty").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResultHolder.fail(staff);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS,
                0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));

        if (!level.isClientSide) {
            StaffBlockProjectile projectile = new StaffBlockProjectile(level, player);
            projectile.setBlockItem(new ItemStack(blockItem));
            projectile.setStartPosition(player.getX(), player.getEyeY(), player.getZ());
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
            level.addFreshEntity(projectile);
        }

        player.getCooldowns().addCooldown(this, SHOOT_COOLDOWN);
        player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(staff, level.isClientSide());
    }

    // ------------------------------------------------------------------
    //  Внешний вид
    // ------------------------------------------------------------------

    @Override
    public boolean isBarVisible(ItemStack staff) {
        return !getStored(staff).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack staff) {
        ItemStack stored = getStored(staff);
        return Math.min(13, Math.round(13.0F * stored.getCount() / MAX_STORED));
    }

    @Override
    public int getBarColor(ItemStack staff) {
        return 0x4FC3F7;
    }

    @Override
    public void appendHoverText(ItemStack staff, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ItemStack stored = getStored(staff);
        if (stored.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.blockstaff.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.blockstaff.stored",
                            stored.getHoverName(), stored.getCount())
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.blockstaff.help").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Если посох уничтожен (лавой и т.п.) — содержимое выпадает наружу. */
    @Override
    public void onDestroyed(ItemEntity itemEntity) {
        ItemStack stored = getStored(itemEntity.getItem());
        if (!stored.isEmpty()) {
            ItemUtils.onContainerDestroyed(itemEntity, Stream.of(stored));
        }
    }

    private static void playInsertSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F);
    }

    private static void playRemoveSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F);
    }

}
