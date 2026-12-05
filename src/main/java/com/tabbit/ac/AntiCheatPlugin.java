package com.tabbit.ac;

import com.tabbit.ac.check.CheckType;
import com.tabbit.ac.command.AntiCheatCommand;
import com.tabbit.ac.config.Settings;
import com.tabbit.ac.data.PlayerData;
import com.tabbit.ac.listener.ChatListener;
import com.tabbit.ac.listener.ClientListener;
import com.tabbit.ac.listener.CombatListener;
import com.tabbit.ac.listener.MovementListener;
import com.tabbit.ac.listener.PlayerListener;
import com.tabbit.ac.listener.WorldListener;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TabbitAntiCheat 主类。
 */
public final class AntiCheatPlugin extends JavaPlugin {

    private static AntiCheatPlugin instance;

    private Settings settings;
    private ViolationManager violations;
    private final Map<UUID, PlayerData> dataMap = new ConcurrentHashMap<>();

    /** 客户端检测器（供监听器与指令共用） */
    private ClientListener clientListener;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        this.settings = Settings.load(getConfig());
        this.violations = new ViolationManager(this);

        this.clientListener = new ClientListener(this);

        register(new MovementListener(this));
        register(new CombatListener(this));
        register(new WorldListener(this));
        register(new ChatListener(this));
        register(this.clientListener);
        register(new PlayerListener(this));

        AntiCheatCommand command = new AntiCheatCommand(this);
        if (getCommand("anticheat") != null) {
            getCommand("anticheat").setExecutor(command);
            getCommand("anticheat").setTabCompleter(command);
        } else {
            getLogger().severe("plugin.yml 中缺少 anticheat 指令定义！");
        }

        // 定期衰减 VL，避免历史误判长期叠加
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (PlayerData data : dataMap.values()) {
                data.decay(45_000L);
            }
        }, 1200L, 1200L);

        getLogger().info("TabbitAntiCheat 已启动，共加载 " + CheckType.values().length + " 项检测。");
    }

    private void register(org.bukkit.event.Listener listener) {
        Bukkit.getPluginManager().registerEvents(listener, this);
    }

    @Override
    public void onDisable() {
        dataMap.clear();
        getLogger().info("TabbitAntiCheat 已卸载。");
    }

    public void reload() {
        reloadConfig();
        this.settings = Settings.load(getConfig());
        if (clientListener != null) {
            clientListener.reloadSignatures();
        }
    }

    public static AntiCheatPlugin get() {
        return instance;
    }

    public Settings settings() {
        return settings;
    }

    public ViolationManager violations() {
        return violations;
    }

    /** 获取（或创建）玩家检测数据 */
    public PlayerData dataOf(Player player) {
        if (player == null) {
            return null;
        }
        return dataMap.computeIfAbsent(player.getUniqueId(), id -> new PlayerData(player));
    }

    public PlayerData dataOf(UUID uuid) {
        return dataMap.get(uuid);
    }

    public void removeData(UUID uuid) {
        dataMap.remove(uuid);
        if (violations != null) {
            violations.clear(uuid);
        }
    }

    public Map<UUID, PlayerData> allData() {
        return dataMap;
    }
}
