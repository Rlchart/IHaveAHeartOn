package me.rlchart.iHaveAHeartOn.TextVisuals;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

public class MessageProviders {
    public static Component ErrorMessage(String in){
        return MiniMessage.miniMessage().deserialize("<#ff004a>⚠ <#cf0554><input>", Placeholder.unparsed("input", in));
    }
    public static Component WarningMessage(String in){
        return MiniMessage.miniMessage().deserialize("<#f8c22b>⚠ <#f79602><input>", Placeholder.unparsed("input", in));
    }
    public static Component SuccessMessage(String in){
        return MiniMessage.miniMessage().deserialize("<#2ecc71>✔ <#a9dfbf><input>", Placeholder.unparsed("input", in));
    }
}
