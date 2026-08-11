package com.ehekufa.blockstaff.entity;

import com.ehekufa.blockstaff.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Снаряд посоха: визуально ведёт себя как снежок (тот же рендер брошенного
 * предмета и та же физика), но пролетает ровно {@link #MAX_DISTANCE} блоков,
 * после чего ставит свой блок в мире.
 */
public class StaffBlockProjectile extends ThrowableProjectile implements ItemSupplier {

    /** Дальность полёта в блоках. */
    public static final double MAX_DISTANCE = 10.0D;

    private static final net.minecraft.network.syncher.EntityDataAccessor<ItemStack> DATA_ITEM =
            net.minecraft.network.syncher.SynchedEntityData.defineId(
                    StaffBlockProjectile.class, net.minecraft.network.syncher.EntityDataSerializers.ITEM_STACK);

    private Vec3 startPosition;

    public StaffBlockProjectile(EntityType<? extends StaffBlockProjectile> type, Level level) {
        super(type, level);
    }

    public StaffBlockProjectile(Level level, LivingEntity shooter) {
        super(ModEntities.STAFF_BLOCK_PROJECTILE.get(), shooter, level);
    }

    public StaffBlockProjectile(Level level, double x, double y, double z) {
        super(ModEntities.STAFF_BLOCK_PROJECTILE.get(), x, y, z, level);
    }

    // ------------------------------------------------------------------
    //  Данные
    // ------------------------------------------------------------------

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ITEM, new ItemStack(Items.STONE));
    }

    public void setBlockItem(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        this.entityData.set(DATA_ITEM, copy);
    }

    public ItemStack getBlockItem() {
        return this.entityData.get(DATA_ITEM);
    }

    @Override
    public ItemStack getItem() {
        return getBlockItem();
    }

    public void setStartPosition(double x, double y, double z) {
        this.startPosition = new Vec3(x, y, z);
    }

    @Override
    protected float getGravity() {
        // Небольшая гравитация, как у снежка, чтобы полёт выглядел живо.
        return 0.03F;
    }

    // ------------------------------------------------------------------
    //  Жизненный цикл
    // ------------------------------------------------------------------

    @Override
    public void tick() {
        if (this.startPosition == null) {
            this.startPosition = this.position();
        }

        super.tick();

        if (this.level().isClientSide) {
            spawnTrailParticles();
            return;
        }

        if (this.isRemoved()) {
            return;
        }

        double travelled = this.position().distanceTo(this.startPosition);
        if (travelled >= MAX_DISTANCE) {
            placeAt(BlockPos.containing(this.position()), Direction.UP);
            discard();
            return;
        }

        // Страховка от «вечного» снаряда.
        if (this.tickCount > 200) {
            discard();
        }
    }

    private void spawnTrailParticles() {
        ItemStack stack = getBlockItem();
        if (stack.isEmpty()) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            this.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, stack),
                    this.getX(), this.getY(), this.getZ(),
                    (this.random.nextDouble() - 0.5D) * 0.1D,
                    (this.random.nextDouble() - 0.5D) * 0.1D,
                    (this.random.nextDouble() - 0.5D) * 0.1D);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide) {
            result.getEntity().hurt(this.damageSources().thrown(this, this.getOwner()), 1.0F);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            BlockPos target = result.getBlockPos().relative(result.getDirection());
            placeAt(target, result.getDirection());
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            discard();
        }
    }

    // ------------------------------------------------------------------
    //  Установка блока
    // ------------------------------------------------------------------

    private void placeAt(BlockPos pos, Direction face) {
        ItemStack stack = getBlockItem();
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }

        Level level = this.level();
        if (!level.isInWorldBounds(pos)) {
            return;
        }

        BlockState existing = level.getBlockState(pos);
        if (!existing.canBeReplaced()) {
            // Пробуем чуть выше — например, снаряд задел ступеньку.
            pos = pos.above();
            existing = level.getBlockState(pos);
            if (!existing.canBeReplaced()) {
                dropSelf(pos);
                return;
            }
        }

        Player owner = this.getOwner() instanceof Player p ? p : null;
        if (owner != null && !level.mayInteract(owner, pos)) {
            dropSelf(pos);
            return;
        }

        ItemStack placeStack = stack.copy();
        placeStack.setCount(1);

        BlockPlaceContext context = new DirectionalPlaceContext(level, pos, face.getOpposite(),
                placeStack, face);

        if (blockItem.place(context).consumesAction()) {
            BlockState placed = level.getBlockState(pos);
            SoundType sound = placed.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            level.gameEvent(GameEvent.BLOCK_PLACE, pos,
                    GameEvent.Context.of(owner, placed));
        } else {
            dropSelf(pos);
        }
    }

    /** Если поставить не вышло — роняем предмет, чтобы блок не исчезал бесследно. */
    private void dropSelf(BlockPos pos) {
        if (this.level() instanceof ServerLevel serverLevel) {
            ItemStack drop = getBlockItem().copy();
            drop.setCount(1);
            net.minecraft.world.level.block.Block.popResource(serverLevel, pos, drop);
        }
    }

    // ------------------------------------------------------------------
    //  Сохранение / сеть
    // ------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        CompoundTag item = new CompoundTag();
        getBlockItem().save(item);
        tag.put("BlockItem", item);
        if (this.startPosition != null) {
            tag.putDouble("StartX", this.startPosition.x);
            tag.putDouble("StartY", this.startPosition.y);
            tag.putDouble("StartZ", this.startPosition.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BlockItem", CompoundTag.TAG_COMPOUND)) {
            setBlockItem(ItemStack.of(tag.getCompound("BlockItem")));
        }
        if (tag.contains("StartX")) {
            this.startPosition = new Vec3(tag.getDouble("StartX"), tag.getDouble("StartY"), tag.getDouble("StartZ"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
