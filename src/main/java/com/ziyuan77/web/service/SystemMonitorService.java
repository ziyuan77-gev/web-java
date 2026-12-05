package com.ziyuan77.web.service;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.ziyuan77.web.util.DateTimes;

/**
 * Replacement for the {@code psutil} based {@code app/utils/system_monitor.py}.
 *
 * <p>CPU and memory come from the JDK's {@link com.sun.management.OperatingSystemMXBean},
 * disks from {@link java.nio.file.FileStore} and the network counters from
 * {@code /proc/net/dev} on Linux (the deployment target); on other operating
 * systems the network counters are reported as zero.</p>
 */
@Service
public class SystemMonitorService {

    private static final Logger log = LoggerFactory.getLogger(SystemMonitorService.class);

    private final com.sun.management.OperatingSystemMXBean osBean =
            (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();

    public Map<String, Object> snapshot() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("system", systemInfo());
        data.put("cpu", cpuInfo());
        data.put("memory", memoryInfo());
        data.put("disk", diskInfo());
        data.put("network", networkInfo());
        data.put("timestamp", DateTimes.dateTime());
        return data;
    }

    public Map<String, Object> systemInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("system", System.getProperty("os.name", "unknown"));
        info.put("release", System.getProperty("os.version", "unknown"));
        info.put("version", System.getProperty("os.version", "unknown") + " ("
                + System.getProperty("os.arch", "") + ")");
        info.put("machine", System.getProperty("os.arch", "unknown"));
        info.put("processor", processorName());
        return info;
    }

    private String processorName() {
        Path cpuinfo = Paths.get("/proc/cpuinfo");
        if (Files.isReadable(cpuinfo)) {
            try {
                for (String line : Files.readAllLines(cpuinfo, StandardCharsets.UTF_8)) {
                    if (line.startsWith("model name")) {
                        int colon = line.indexOf(':');
                        if (colon > 0) {
                            return line.substring(colon + 1).trim();
                        }
                    }
                }
            } catch (IOException ex) {
                log.debug("Unable to read /proc/cpuinfo: {}", ex.getMessage());
            }
        }
        return System.getProperty("os.arch", "unknown");
    }

    public Map<String, Object> cpuInfo() {
        double load = osBean.getCpuLoad();
        double percent = load < 0 ? 0 : Math.round(load * 1000) / 10.0;
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("percent", List.of(percent));
        info.put("count", Runtime.getRuntime().availableProcessors());
        info.put("freq_current", cpuFrequency());
        info.put("freq_min", cpuFrequency());
        info.put("freq_max", cpuFrequency());
        return info;
    }

    private double cpuFrequency() {
        Path cpuinfo = Paths.get("/proc/cpuinfo");
        if (Files.isReadable(cpuinfo)) {
            try {
                for (String line : Files.readAllLines(cpuinfo, StandardCharsets.UTF_8)) {
                    if (line.startsWith("cpu MHz")) {
                        int colon = line.indexOf(':');
                        if (colon > 0) {
                            return Double.parseDouble(line.substring(colon + 1).trim());
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Unable to read CPU frequency: {}", ex.getMessage());
            }
        }
        return 0;
    }

    public Map<String, Object> memoryInfo() {
        long total = osBean.getTotalMemorySize();
        long free = osBean.getFreeMemorySize();
        long used = total - free;
        long swapTotal = Math.max(0, osBean.getTotalSwapSpaceSize());
        long swapFree = Math.max(0, osBean.getFreeSwapSpaceSize());
        long swapUsed = swapTotal - swapFree;

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("total", total);
        info.put("available", free);
        info.put("percent", total == 0 ? 0 : Math.round(used * 1000.0 / total) / 10.0);
        info.put("used", used);
        info.put("swap_total", swapTotal);
        info.put("swap_used", swapUsed);
        info.put("swap_percent", swapTotal == 0 ? 0
                : Math.round(swapUsed * 1000.0 / swapTotal) / 10.0);
        return info;
    }

    public List<Map<String, Object>> diskInfo() {
        List<Map<String, Object>> partitions = new ArrayList<>();
        for (Path root : java.nio.file.FileSystems.getDefault().getRootDirectories()) {
            try {
                java.nio.file.FileStore store = Files.getFileStore(root);
                long total = store.getTotalSpace();
                if (total <= 0) {
                    continue;
                }
                long free = store.getUsableSpace();
                long used = total - free;
                Map<String, Object> partition = new LinkedHashMap<>();
                partition.put("device", String.valueOf(store.name()));
                partition.put("mountpoint", root.toString());
                partition.put("fstype", store.type());
                partition.put("total", total);
                partition.put("used", used);
                partition.put("free", free);
                partition.put("percent", Math.round(used * 1000.0 / total) / 10.0);
                partitions.add(partition);
            } catch (IOException ex) {
                log.debug("Unable to inspect {}: {}", root, ex.getMessage());
            }
        }
        return partitions;
    }

    public Map<String, Object> networkInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        long bytesSent = 0;
        long bytesRecv = 0;
        long packetsSent = 0;
        long packetsRecv = 0;

        Path dev = Paths.get("/proc/net/dev");
        if (Files.isReadable(dev)) {
            try {
                for (String line : Files.readAllLines(dev, StandardCharsets.UTF_8)) {
                    if (line.indexOf(':') < 0) {
                        continue;
                    }
                    String data = line.substring(line.indexOf(':') + 1).trim();
                    String[] fields = data.split("\\s+");
                    if (fields.length < 10) {
                        continue;
                    }
                    bytesRecv += Long.parseLong(fields[0]);
                    packetsRecv += Long.parseLong(fields[1]);
                    bytesSent += Long.parseLong(fields[8]);
                    packetsSent += Long.parseLong(fields[9]);
                }
            } catch (Exception ex) {
                log.debug("Unable to read /proc/net/dev: {}", ex.getMessage());
            }
        }

        info.put("bytes_sent", bytesSent);
        info.put("bytes_recv", bytesRecv);
        info.put("packets_sent", packetsSent);
        info.put("packets_recv", packetsRecv);
        return info;
    }
}
