package com.jfant.specter.commands;

import com.jfant.specter.core.commands.Command;
import com.jfant.specter.core.systems.modules.Modules;
import com.jfant.specter.modules.CaveAnalyzer;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;

public class CavesCommand extends Command {
   public CavesCommand() {
      super("caves", "Lists the nearest caves Cave Analyzer predicted from the world seed, with distance and direction.");
   }

   @Override
   public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
      builder.executes(context -> {
         CaveAnalyzer module = Modules.get().get(CaveAnalyzer.class);
         if (module == null || !module.isActive()) {
            this.info("Cave Analyzer is off - switch it on (with Seed Caves) first.", new Object[0]);
            return 1;
         }
         for (String line : module.nearestSeedCaves(8)) this.info(line, new Object[0]);
         return 1;
      });
   }
}
