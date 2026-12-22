package local.primordial.smoke;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import local.primordial.baihu.BaihuContent;
import local.primordial.baihu.BaihuWorldgen;
import local.primordial.fauna.FaunaContent;
import local.primordial.qinglong.LandMonsters;
import local.primordial.qinglong.QinglongContent;
import local.primordial.qinglong.QinglongWorldgen;
import local.primordial.xuanwu.XuanwuContent;
import local.primordial.xuanwu.XuanwuWorldgen;
import local.primordial.zhuque.ZhuqueContent;
import local.primordial.zhuque.ZhuqueWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** What the four lands hold: their own monsters, the overworld's ores, landmarks at any height, a forest, and a sea half frozen. */
@GameTestHolder("primordial")
@PrefixGameTestTemplate(false)
public final class GuardianLandGameTests {
    private static final Map<ResourceKey<Biome>,List<EntityType<?>>> OWN() {
        return Map.of(QinglongWorldgen.BIOME,List.of(QinglongContent.JIAO.get()),BaihuWorldgen.BIOME,List.of(BaihuContent.WRAITH.get()),
            ZhuqueWorldgen.BIOME,List.of(ZhuqueContent.CROW.get(),FaunaContent.BIFANG.get()),XuanwuWorldgen.BIOME,List.of(XuanwuContent.SERPENT.get()));
    }
    private static Biome biome(ServerLevel level,ResourceKey<Biome> key) {return level.registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(key);}
    private static boolean grow(ServerLevel level,String feature,BlockPos at) {
        return level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(new ResourceLocation("primordial",feature))
            .place(level,level.getChunkSource().getGenerator(),level.random,at);
    }

    /** a cleared stage of 25x25, from y=66 to 125, put back as it was afterwards; the check gets the middle of its floor, y=70 */
    private static void stage(GameTestHelper helper,Consumer<BlockPos> check) {
        var level=helper.getLevel();var p=helper.absolutePos(BlockPos.ZERO);var middle=new BlockPos(p.getX(),70,p.getZ());
        var before=new HashMap<BlockPos,BlockState>();
        try{
            for(var q:BlockPos.betweenClosed(middle.offset(-12,-4,-12),middle.offset(12,55,12))){
                var s=level.getBlockState(q);if(!s.isAir()){before.put(q.immutable(),s);level.setBlock(q,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);}
            }
            check.accept(middle);
        }finally{
            for(var q:BlockPos.betweenClosed(middle.offset(-12,-4,-12),middle.offset(12,55,12)))
                level.setBlock(q,before.getOrDefault(q,Blocks.AIR.defaultBlockState()),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        }
    }
    private static void floor(ServerLevel level,BlockPos middle,Block block) {
        for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++)for(int y=-3;y<0;y++)level.setBlock(middle.offset(x,y,z),block.defaultBlockState(),2);
    }
    private static Map<Block,Integer> count(ServerLevel level,BlockPos middle) {
        var found=new HashMap<Block,Integer>();
        for(var q:BlockPos.betweenClosed(middle.offset(-12,-4,-12),middle.offset(12,55,12)))found.merge(level.getBlockState(q).getBlock(),1,Integer::sum);
        return found;
    }

    /** each land lists its own monsters among those that spawn of themselves */
    @GameTest(template="empty",batch="guardian_lands") public static void ownMonstersAreListed(GameTestHelper helper) {
        OWN().forEach((key,own)->{
            var seen=new ArrayList<EntityType<?>>();
            for(var s:biome(helper.getLevel(),key).getMobSettings().getMobs(MobCategory.MONSTER).unwrap())seen.add(s.type);
            helper.assertTrue(seen.containsAll(own),key.location()+" lacks one of its own monsters: "+seen);
        });
        helper.succeed();
    }

    /** what keeps the lands peopled: one of their own is set on open ground near by, on its feet, at its hour and no other */
    @GameTest(template="empty",batch="guardian_lands") public static void landsKeepTheirOwnMonsters(GameTestHelper helper) {
        var level=helper.getLevel();long time=level.getDayTime();
        // bare ground far from the other tests, whose lamps and walls would keep monsters off
        var p=new BlockPos(50008,0,50008);for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)level.getChunk((p.getX()>>4)+dx,(p.getZ()>>4)+dz);
        for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){int x1=p.getX()+x,z1=p.getZ()+z;level.setBlock(new BlockPos(x1,level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,x1,z1)-1,z1),Blocks.GRASS_BLOCK.defaultBlockState(),2);}
        try{
            for(boolean day:new boolean[]{true,false}){
                level.setDayTime(day?6000:18000);level.updateSkyBrightness();
                int came=0;
                for(int i=0;i<200;i++){
                    var mob=LandMonsters.come(level,BaihuContent.WRAITH.get(),p.getX()+level.random.nextInt(17)-8,p.getZ()+level.random.nextInt(17)-8);
                    if(mob==null)continue;
                    came++;helper.assertTrue(level.canSeeSky(mob.blockPosition())&&!level.getBlockState(mob.blockPosition().below()).isAir(),"it came at "+mob.blockPosition());mob.discard();
                }
                helper.assertTrue(day?came==0:came>10,"day="+day+": "+came+" of 200 came");
            }
        }finally{level.setDayTime(time);level.updateSkyBrightness();}
        // each land but the south by night has one to send
        helper.assertTrue(LandMonsters.own(QinglongWorldgen.BIOME)==QinglongContent.JIAO.get()&&LandMonsters.own(BaihuWorldgen.BIOME)==BaihuContent.WRAITH.get()
            &&LandMonsters.own(ZhuqueWorldgen.BIOME)==ZhuqueContent.CROW.get()&&LandMonsters.own(XuanwuWorldgen.BIOME)==XuanwuContent.SERPENT.get()
            &&LandMonsters.own(net.minecraft.world.level.biome.Biomes.PLAINS)==null,"the wrong monster for a land");
        helper.succeed();
    }

    /** both gates a natural spawn passes, the placement rule and the monster's own check, open for each at its hour, and below y=95 */
    @GameTest(template="empty",batch="guardian_lands") public static void ownMonstersMaySpawn(GameTestHelper helper) {
        var level=helper.getLevel();long time=level.getDayTime();
        // the open ground as it lies: its sky light is already known, which a cleared stage must wait for
        // the tests stand under real hills, and where depends on how many tests there are: the nearest ground low enough to try the old limit
        BlockPos found=null;var origin=helper.absolutePos(BlockPos.ZERO);
        for(int k=0;k<169&&found==null;k++){
            var p=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,origin.offset((k%13-6)*8,0,(k/13-6)*8));
            if(p.getY()<95&&level.isLoaded(p)&&level.getFluidState(p.below()).isEmpty()&&level.isEmptyBlock(p.offset(4,0,0))&&level.getBrightness(net.minecraft.world.level.LightLayer.SKY,p)==15)found=p;
        }
        helper.assertTrue(found!=null,"no ground under y=95 near "+origin);
        var at=found;var trunk=at.offset(4,0,0);
        var ground=level.getBlockState(at.below());var there=level.getBlockState(trunk);
        level.setBlock(at.below(),Blocks.GRASS_BLOCK.defaultBlockState(),2);level.setBlock(trunk,ZhuqueContent.LOG.get().defaultBlockState(),2);
        try{
            for(boolean day:new boolean[]{true,false}){
                level.setDayTime(day?6000:18000);level.updateSkyBrightness();
                for(EntityType<?> type:day?List.of(ZhuqueContent.CROW.get(),FaunaContent.BIFANG.get()):List.of(QinglongContent.JIAO.get(),BaihuContent.WRAITH.get(),FaunaContent.BIFANG.get())){
                    int rule=0,self=0;
                    for(int i=0;i<200;i++){
                        if(SpawnPlacements.checkSpawnRules(type,level,MobSpawnType.NATURAL,at,level.random))rule++;
                        var mob=(Mob)type.create(level);mob.moveTo(at.getX()+0.5,at.getY(),at.getZ()+0.5,0,0);
                        if(mob.checkSpawnRules(level,MobSpawnType.NATURAL)&&mob.checkSpawnObstruction(level))self++;
                    }
                    helper.assertTrue(rule>0,type+" is never let in by its placement rule, day="+day);
                    helper.assertTrue(self==200,type+" refuses the place itself, day="+day+": "+self);
                }
            }
        }finally{level.setDayTime(time);level.updateSkyBrightness();level.setBlock(at.below(),ground,2);level.setBlock(trunk,there,2);}
        helper.succeed();
    }

    /** the serpent spawns in water, day or night: its placement rule asks for it, and the creature itself must not refuse it */
    @GameTest(template="empty",batch="guardian_lands") public static void serpentsSpawnInTheSea(GameTestHelper helper) {
        var level=helper.getLevel();
        stage(helper,at->{
            floor(level,at,Blocks.STONE);
            for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++)for(int y=0;y<5;y++)
                level.setBlock(at.offset(x,y,z),(Math.max(Math.abs(x),Math.abs(z))==12?Blocks.STONE:Blocks.WATER).defaultBlockState(),2);
            var deep=at.above(2);
            for(EntityType<?> type:List.of(XuanwuContent.SERPENT.get(),FaunaContent.LAMPFISH.get())){
                var mob=(Mob)type.create(level);mob.moveTo(deep.getX()+0.5,deep.getY(),deep.getZ()+0.5,0,0);
                helper.assertTrue(net.minecraft.world.level.NaturalSpawner.isSpawnPositionOk(SpawnPlacements.getPlacementType(type),level,deep,type),type+" has no place in water");
                helper.assertTrue(mob.checkSpawnRules(level,MobSpawnType.NATURAL)&&mob.checkSpawnObstruction(level),type+" refuses the water");
            }
            helper.assertTrue(SpawnPlacements.checkSpawnRules(XuanwuContent.SERPENT.get(),level,MobSpawnType.NATURAL,deep,level.random),"the serpent is not let in by its rule");
        });
        helper.succeed();
    }

    /** every ore of the plains, and the stones among them, in the plains' order */
    @GameTest(template="empty",batch="guardian_lands") public static void overworldOresInEveryLand(GameTestHelper helper) {
        var plains=ores(helper,net.minecraft.world.level.biome.Biomes.PLAINS);
        helper.assertTrue(plains.size()>=20,"the plains hold only "+plains);
        for(var key:OWN().keySet()){
            var here=ores(helper,key);here.retainAll(plains);
            // the pale wastes leave out the granite that would show pink on their hills
            var wanted=new ArrayList<>(plains);if(key==BaihuWorldgen.BIOME)wanted.remove("minecraft:ore_granite_upper");
            helper.assertTrue(here.equals(wanted),key.location()+" holds "+here+" and not "+wanted);
        }
        helper.succeed();
    }
    private static List<String> ores(GameTestHelper helper,ResourceKey<Biome> key) {
        var found=new ArrayList<String>();
        for(var feature:biome(helper.getLevel(),key).getGenerationSettings().features().get(6))
            feature.unwrapKey().map(k->k.location().toString()).filter(id->id.startsWith("minecraft:ore_")).ifPresent(found::add);
        return found;
    }

    /** a giant sword looks like iron and gold, and gives neither beyond a few nuggets */
    @GameTest(template="empty",batch="guardian_lands") public static void giantSwordsAreNoIronMine(GameTestHelper helper) {
        var level=helper.getLevel();
        stage(helper,at->{
            floor(level,at,Blocks.STONE);
            helper.assertTrue(grow(level,"giant_sword",at),"no sword on a flat floor");
            var found=count(level,at);
            helper.assertTrue(!found.containsKey(Blocks.IRON_BLOCK)&&!found.containsKey(Blocks.GOLD_BLOCK),"real iron or gold in a sword: "+found);
            int edge=found.getOrDefault(BaihuContent.OLD_BLADE_IRON.get(),0),gilding=found.getOrDefault(BaihuContent.FADED_GILDING.get(),0);
            helper.assertTrue(edge>=30&&gilding==3,"edge "+edge+" gilding "+gilding);
            var pick=new ItemStack(Items.IRON_PICKAXE);int nuggets=0;
            for(int i=0;i<1000;i++)for(var drop:Block.getDrops(BaihuContent.OLD_BLADE_IRON.get().defaultBlockState(),level,at,null,null,pick)){
                helper.assertTrue(drop.is(Items.IRON_NUGGET),"an edge gave "+drop);nuggets+=drop.getCount();}
            helper.assertTrue(nuggets>150&&nuggets<350,"1000 edges gave "+nuggets+" nuggets");
            for(int i=0;i<100;i++)for(var drop:Block.getDrops(BaihuContent.FADED_GILDING.get().defaultBlockState(),level,at,null,null,pick))
                helper.assertTrue(drop.is(Items.GOLD_NUGGET)&&drop.getCount()==1,"gilding gave "+drop);
            pick.enchant(Enchantments.SILK_TOUCH,1);
            for(var block:List.of(BaihuContent.OLD_BLADE_IRON.get(),BaihuContent.FADED_GILDING.get())){
                var drops=Block.getDrops(block.defaultBlockState(),level,at,null,null,pick);
                helper.assertTrue(drops.size()==1&&drops.get(0).is(block.asItem()),"Silk Touch took "+drops);
                helper.assertTrue(pick.isCorrectToolForDrops(block.defaultBlockState()),block+" is not for pickaxes");
            }
        });
        helper.succeed();
    }

    /** the landmarks once kept to y=95 and above stand on ground at y=70 */
    @GameTest(template="empty",batch="guardian_lands") public static void landmarksStandOnLowGround(GameTestHelper helper) {
        var level=helper.getLevel();
        for(var feature:List.of("copper_spire","cloudrock_layer","blade_stones"))stage(helper,at->{
            floor(level,at,Blocks.STONE);
            helper.assertTrue(grow(level,feature,at),feature+" refused ground at y=70");
            helper.assertTrue(!count(level,at).containsKey(Blocks.IRON_BLOCK),feature+" holds an iron block");
        });
        helper.succeed();
    }

    /** a giant oak grows on a slope of one in two, its trunk footed in the ground; not on bare rock, nor through another crown */
    @GameTest(template="empty",batch="guardian_lands") public static void giantOaksGrowOnSlopes(GameTestHelper helper) {
        var level=helper.getLevel();
        stage(helper,at->{
            for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++)for(int y=-4;y<Math.floorDiv(x,2);y++)level.setBlock(at.offset(x,y,z),Blocks.DIRT.defaultBlockState(),2);
            helper.assertTrue(grow(level,"grove_giant_oak",at),"no oak on a slope");
            var found=count(level,at);
            helper.assertTrue(found.getOrDefault(Blocks.OAK_LOG,0)>=80&&found.getOrDefault(Blocks.OAK_LEAVES,0)>=150,"a poor oak: "+found);
            for(int x=0;x<=1;x++)for(int z=0;z<=1;z++)helper.assertTrue(level.getBlockState(at.offset(x,-1,z)).isSolidRender(level,at.offset(x,-1,z)),"the trunk hangs in the air");
            helper.assertTrue(!grow(level,"grove_giant_oak",at.offset(3,1,3)),"an oak grew through another's crown");
        });
        stage(helper,at->{floor(level,at,Blocks.CALCITE);helper.assertTrue(!grow(level,"grove_giant_oak",at),"an oak on bare rock");});
        helper.succeed();
    }

    /** the Tide Sea freezes in patches: neither one sheet of ice nor open throughout */
    @GameTest(template="empty",batch="guardian_lands") public static void tideSeaIsPartlyFrozen(GameTestHelper helper) {
        var sea=biome(helper.getLevel(),XuanwuWorldgen.BIOME);int frozen=0,all=0;
        for(int x=0;x<128;x++)for(int z=0;z<128;z++){all++;if(sea.coldEnoughToSnow(new BlockPos(x*12-3000,62,z*12+2000)))frozen++;}
        double share=frozen/(double)all;
        System.out.println("[guardian lands] tide sea frozen "+share);
        helper.assertTrue(share>0.2&&share<0.8,"frozen share "+share);
        helper.succeed();
    }
}
