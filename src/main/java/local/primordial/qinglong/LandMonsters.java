package local.primordial.qinglong;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;

/**
 * Keeps a guardian's land peopled with its own monster: the thunder jiao, the blade wraith, the ember crow, the serpent.
 * They come only to open ground (or open water), one place in a hundred or more of those a natural spawn tries, while the
 * caves beneath fill the world's monster cap within seconds; so, like the phantom, they are sent to the player beside
 * that cap. Each still obeys its own rule of hour, light and place. The Bifang, a rare elite, is left to chance.
 */
public final class LandMonsters {
    /** how far about a player they are counted, and how near and far they come */
    private static final int AROUND=96,NEAREST=28,FARTHEST=72,TRIES=24;
    private LandMonsters() {}

    /** the monster of a land, or null where there is none */
    public static EntityType<? extends Mob> own(ResourceKey<Biome> land) {
        return land==QinglongWorldgen.BIOME?QinglongContent.JIAO.get():land==local.primordial.baihu.BaihuWorldgen.BIOME?local.primordial.baihu.BaihuContent.WRAITH.get()
            :land==local.primordial.zhuque.ZhuqueWorldgen.BIOME?local.primordial.zhuque.ZhuqueContent.CROW.get()
            :land==local.primordial.xuanwu.XuanwuWorldgen.BIOME?local.primordial.xuanwu.XuanwuContent.SERPENT.get():null;
    }

    /** every two seconds for each player: one more of the land's own, if there are too few about */
    static void visit(ServerLevel level,ServerPlayer player) {
        int wanted=WorldConfig.landMonsters();
        if(wanted<=0||level.getDifficulty()==Difficulty.PEACEFUL||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))return;
        // on the ground or in the water, not down in the caves
        if(player.getY()<level.getSeaLevel()-24)return;
        var land=level.getBiome(player.blockPosition()).unwrapKey().orElse(null);if(land==null)return;
        var type=own(land);if(type==null)return;
        if(level.getEntities(type,new AABB(player.blockPosition()).inflate(AROUND),Mob::isAlive).size()>=wanted)return;
        var random=level.random;
        for(int i=0;i<TRIES;i++){
            double angle=random.nextDouble()*Math.PI*2,far=NEAREST+random.nextInt(FARTHEST-NEAREST+1);
            int x=(int)Math.floor(player.getX()+Math.cos(angle)*far),z=(int)Math.floor(player.getZ()+Math.sin(angle)*far);
            if(!level.isPositionEntityTicking(new BlockPos(x,player.getBlockY(),z)))continue;
            if(!level.getBiome(new BlockPos(x,level.getSeaLevel(),z)).is(land))continue;
            if(come(level,type,x,z)!=null)return;
        }
    }

    /** one of a kind set down in a column, by every check of a natural spawn but the cap; null if the place or the hour is wrong */
    public static Mob come(ServerLevel level,EntityType<? extends Mob> type,int x,int z) {
        var placement=SpawnPlacements.getPlacementType(type);
        int y=level.getHeight(SpawnPlacements.getHeightmapType(type),x,z);
        if(placement==SpawnPlacements.Type.IN_WATER)y+=level.random.nextInt(Math.max(1,level.getSeaLevel()-y));
        var at=new BlockPos(x,y,z);
        if(level.hasNearbyAlivePlayer(x+0.5,y,z+0.5,24)||!NaturalSpawner.isSpawnPositionOk(placement,level,at,type)
            ||!SpawnPlacements.checkSpawnRules(type,level,MobSpawnType.NATURAL,at,level.random)||!level.noCollision(type.getAABB(x+0.5,y,z+0.5)))return null;
        var mob=type.create(level);if(mob==null)return null;
        mob.moveTo(x+0.5,y,z+0.5,level.random.nextFloat()*360,0);
        if(!ForgeEventFactory.checkSpawnPosition(mob,level,MobSpawnType.NATURAL))return null;
        ForgeEventFactory.onFinalizeSpawn(mob,level,level.getCurrentDifficultyAt(at),MobSpawnType.NATURAL,null,null);
        level.addFreshEntityWithPassengers(mob);
        return mob.isRemoved()?null:mob;
    }
}
