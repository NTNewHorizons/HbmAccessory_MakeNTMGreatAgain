渊蚀大狮鹫（Europa Archgriffin）备用归档说明
================================================

一、已移入本目录的独立文件（原路径对照）
[java/]
- EntityEuropaArchgriffin.java   <- src/main/java/com/makentmgreatagain/europa/entity/EntityEuropaArchgriffin.java
- EntityArchgriffinAcidBall.java <- src/main/java/com/makentmgreatagain/europa/entity/EntityArchgriffinAcidBall.java
- ItemArchgriffinBait.java       <- src/main/java/com/makentmgreatagain/europa/ItemArchgriffinBait.java
- ModelEuropaArchgriffin.java    <- src/main/java/com/makentmgreatagain/client/ModelEuropaArchgriffin.java
- RenderEuropaArchgriffin.java   <- src/main/java/com/makentmgreatagain/client/RenderEuropaArchgriffin.java
- RenderArchgriffinAcidBall.java <- src/main/java/com/makentmgreatagain/client/RenderArchgriffinAcidBall.java

[textures/]
- europa_archgriffin.png         <- src/main/resources/assets/makentmgreatagain/textures/entity/europa_archgriffin.png
- europa_archgriffin_glow.png    <- src/main/resources/assets/makentmgreatagain/textures/entity/europa_archgriffin_glow.png
- archgriffin_bait.png           <- src/main/resources/assets/makentmgreatagain/textures/items/archgriffin_bait.png
- europa_starmap_core.png        <- src/main/resources/assets/makentmgreatagain/textures/items/europa_starmap_core.png

二、已从主工程移除的接入点摘要（如需恢复可参考）
1. CommonProxy.java:
   - EntityRegistry ID 20: mnga_europa_archgriffin (EntityEuropaArchgriffin)
   - EntityRegistry ID 21: mnga_archgriffin_acid_ball (EntityArchgriffinAcidBall)
2. ClientProxy.java:
   - RenderEuropaArchgriffin & RenderArchgriffinAcidBall
3. ModItems.java:
   - archgriffin_bait (ItemArchgriffinBait)
   - europa_starmap_core (makeSimpleResource)
4. ModRecipes.java:
   - OreDictionary "europaAcidFish" (4 种欧罗巴酸鱼) + archgriffin_bait 配方（酸鱼 + 不稳态X晶体 + 高纯硅晶甲片）
5. ItemEuropaSpawnEgg.java:
   - META_ARCHGRIFFIN = 11 (base 0x3B342E, spot 0x46E8A6)
6. EuropaSaveRecipeController.java & MakeNTMGreatAgain.java:
   - 航天版 (NTM: Space) + 欧罗巴失联开局：空白星图导航硬盘强制需求 europa_starmap_core 的动态配方覆写（装配机/精密装配机/铁砧/焊接站/工作台）与重载回调
7. zh_CN.lang / en_US.lang:
   - entity.makentmgreatagain.mnga_europa_archgriffin.name=渊蚀大狮鹫 / Europa Archgriffin
   - item.europa_starmap_core.name=渊蚀星图晶核 / Corroded Starmap Core
   - item.archgriffin_bait.name=皇鹫酸腥诱饵 / Archgriffin Acid Lure
   - item.archgriffin_bait.desc=在欧罗巴露天地面右键放置，引来高空巨型渊蚀大狮鹫 / Right-click outdoors on Europa to lure down the colossal Archgriffin
   - death.attack.archgriffin_acid=%1$s 被渊蚀大狮鹫的强酸吐息熔成了渣 / %1$s was dissolved by an Archgriffin's acid volley
