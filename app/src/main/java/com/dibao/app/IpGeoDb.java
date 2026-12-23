package com.dibao.app;

import android.content.Context;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 离线 IP 归属国查询。数据来自 DB-IP（CC BY 4.0），打包在 assets/ipcountry.dat，只覆盖 IPv4。
 * 用法：getInstance(context).lookup("1.2.3.4") 返回国家码（如 "DE"），查不到返回 null。
 */
public class IpGeoDb {

    private static IpGeoDb instance;

    private int[] starts;
    private int[] ends;
    private byte[] ccIndex;
    private String[] countries;
    private boolean loaded = false;

    private static final Map<String, String> CN_NAMES = new HashMap<>();

    static {
        CN_NAMES.put("CN", "中国");
        CN_NAMES.put("HK", "中国香港");
        CN_NAMES.put("MO", "中国澳门");
        CN_NAMES.put("TW", "中国台湾");
        CN_NAMES.put("US", "美国");
        CN_NAMES.put("CA", "加拿大");
        CN_NAMES.put("MX", "墨西哥");
        CN_NAMES.put("BR", "巴西");
        CN_NAMES.put("AR", "阿根廷");
        CN_NAMES.put("CL", "智利");
        CN_NAMES.put("CO", "哥伦比亚");
        CN_NAMES.put("JP", "日本");
        CN_NAMES.put("KR", "韩国");
        CN_NAMES.put("KP", "朝鲜");
        CN_NAMES.put("MN", "蒙古");
        CN_NAMES.put("SG", "新加坡");
        CN_NAMES.put("MY", "马来西亚");
        CN_NAMES.put("TH", "泰国");
        CN_NAMES.put("VN", "越南");
        CN_NAMES.put("PH", "菲律宾");
        CN_NAMES.put("ID", "印度尼西亚");
        CN_NAMES.put("IN", "印度");
        CN_NAMES.put("PK", "巴基斯坦");
        CN_NAMES.put("BD", "孟加拉国");
        CN_NAMES.put("LK", "斯里兰卡");
        CN_NAMES.put("NP", "尼泊尔");
        CN_NAMES.put("KH", "柬埔寨");
        CN_NAMES.put("LA", "老挝");
        CN_NAMES.put("MM", "缅甸");
        CN_NAMES.put("BN", "文莱");
        CN_NAMES.put("KZ", "哈萨克斯坦");
        CN_NAMES.put("UZ", "乌兹别克斯坦");
        CN_NAMES.put("RU", "俄罗斯");
        CN_NAMES.put("UA", "乌克兰");
        CN_NAMES.put("BY", "白俄罗斯");
        CN_NAMES.put("PL", "波兰");
        CN_NAMES.put("DE", "德国");
        CN_NAMES.put("FR", "法国");
        CN_NAMES.put("GB", "英国");
        CN_NAMES.put("IE", "爱尔兰");
        CN_NAMES.put("NL", "荷兰");
        CN_NAMES.put("BE", "比利时");
        CN_NAMES.put("LU", "卢森堡");
        CN_NAMES.put("CH", "瑞士");
        CN_NAMES.put("AT", "奥地利");
        CN_NAMES.put("IT", "意大利");
        CN_NAMES.put("ES", "西班牙");
        CN_NAMES.put("PT", "葡萄牙");
        CN_NAMES.put("SE", "瑞典");
        CN_NAMES.put("NO", "挪威");
        CN_NAMES.put("DK", "丹麦");
        CN_NAMES.put("FI", "芬兰");
        CN_NAMES.put("IS", "冰岛");
        CN_NAMES.put("CZ", "捷克");
        CN_NAMES.put("SK", "斯洛伐克");
        CN_NAMES.put("HU", "匈牙利");
        CN_NAMES.put("RO", "罗马尼亚");
        CN_NAMES.put("BG", "保加利亚");
        CN_NAMES.put("GR", "希腊");
        CN_NAMES.put("TR", "土耳其");
        CN_NAMES.put("IL", "以色列");
        CN_NAMES.put("SA", "沙特阿拉伯");
        CN_NAMES.put("AE", "阿联酋");
        CN_NAMES.put("QA", "卡塔尔");
        CN_NAMES.put("KW", "科威特");
        CN_NAMES.put("IR", "伊朗");
        CN_NAMES.put("IQ", "伊拉克");
        CN_NAMES.put("EG", "埃及");
        CN_NAMES.put("ZA", "南非");
        CN_NAMES.put("NG", "尼日利亚");
        CN_NAMES.put("KE", "肯尼亚");
        CN_NAMES.put("AU", "澳大利亚");
        CN_NAMES.put("NZ", "新西兰");
        CN_NAMES.put("XX", "未知");
        CN_NAMES.put("ZZ", "未知");
    }

    public static synchronized IpGeoDb getInstance(Context context) {
        if (instance == null) instance = new IpGeoDb();
        instance.load(context.getApplicationContext());
        return instance;
    }

    private synchronized void load(Context context) {
        if (loaded) return;
        loaded = true;
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(
                context.getAssets().open("ipcountry.dat"), 1 << 16))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (magic[0] != 'D' || magic[1] != 'B' || magic[2] != 'C' || magic[3] != 'N') return;
            in.readUnsignedByte();
            int countryCount = in.readUnsignedShort();
            int entryCount = in.readInt();
            countries = new String[countryCount];
            byte[] cc = new byte[2];
            for (int i = 0; i < countryCount; i++) {
                in.readFully(cc);
                countries[i] = new String(cc, "US-ASCII");
            }
            starts = new int[entryCount];
            ends = new int[entryCount];
            ccIndex = new byte[entryCount];
            for (int i = 0; i < entryCount; i++) {
                starts[i] = in.readInt();
                ends[i] = in.readInt();
                ccIndex[i] = in.readByte();
            }
        } catch (Exception e) {
            LogUtil.log("加载 IP 归属库失败", e);
            starts = null;
        }
    }

    /** 传 IPv4 字符串，返回国家码；无数据/查不到返回 null */
    public String lookup(String ip) {
        if (starts == null || ip == null || ip.isEmpty()) return null;
        int key = ipv4ToInt(ip);
        if (key == -1) return null;
        int lo = 0;
        int hi = starts.length - 1;
        int found = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (Integer.compareUnsigned(starts[mid], key) <= 0) {
                found = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        if (found < 0) return null;
        if (Integer.compareUnsigned(ends[found], key) < 0) return null;   // 落在未分配的空洞
        int idx = ccIndex[found] & 0xFF;
        if (idx >= countries.length) return null;
        return countries[idx];
    }

    public String countryName(String code) {
        if (code == null) return null;
        String name = CN_NAMES.get(code);
        return name == null ? code : name;
    }

    /** 只接受标准点分 IPv4，非法返回 -1 */
    private static int ipv4ToInt(String ip) {
        int[] parts = new int[4];
        int idx = 0;
        int current = 0;
        boolean hasDigit = false;
        for (int i = 0; i < ip.length(); i++) {
            char c = ip.charAt(i);
            if (c == '.') {
                if (!hasDigit || idx >= 3) return -1;
                parts[idx++] = current;
                current = 0;
                hasDigit = false;
            } else if (c >= '0' && c <= '9') {
                current = current * 10 + (c - '0');
                if (current > 255) return -1;
                hasDigit = true;
            } else {
                return -1;
            }
        }
        if (!hasDigit || idx != 3) return -1;
        parts[3] = current;
        return (parts[0] << 24) | (parts[1] << 16) | (parts[2] << 8) | parts[3];
    }
}
