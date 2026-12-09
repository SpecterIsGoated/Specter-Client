package com.jfant.specter.commands;

import com.jfant.specter.core.commands.Command;
import com.jfant.specter.modules.NameIntel;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.List;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;

public class NameIntelCommand extends Command {
   public NameIntelCommand() {
      super("name-intel", "Lists the names Name Intel has read: signs, banners, heads and pet owners.");
   }

   @Override
   public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
      builder.executes(context -> {
         this.print(NameIntel.get().all(), 20);
         return 1;
      });
      builder.then(literal("list").then(argument("count", IntegerArgumentType.integer(1, 200)).executes(context -> {
         this.print(NameIntel.get().all(), IntegerArgumentType.getInteger(context, "count"));
         return 1;
      })).executes(context -> {
         this.print(NameIntel.get().all(), 20);
         return 1;
      }));
      builder.then(literal("search").then(argument("text", StringArgumentType.greedyString()).executes(context -> {
         this.print(NameIntel.get().search(StringArgumentType.getString(context, "text")), 30);
         return 1;
      })));
      builder.then(literal("clear").executes(context -> {
         NameIntel.get().clear();
         this.info("Forgot every name read in this session.", new Object[0]);
         return 1;
      }));
   }

   private void print(List<NameIntel.Entry> entries, int max) {
      if (entries.isEmpty()) {
         this.info("Nothing read yet. Switch Name Intel on and move around: signs, banners and heads arrive with the chunks.", new Object[0]);
         return;
      }
      this.info("%d found (nearest first):", new Object[]{entries.size()});
      for (int i = 0; i < Math.min(max, entries.size()); i++) {
         NameIntel.Entry e = entries.get(i);
         this.info("  %s at %d, %d, %d: %s", new Object[]{e.kind().title, e.x(), e.y(), e.z(), e.shownText()});
      }
   }
}
