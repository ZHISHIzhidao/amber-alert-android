package com.amberalert.cn;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析“公安部儿童失踪信息紧急发布平台”官方微博的新浪新闻公开页面（服务端渲染的 HTML）。
 * 只做文本提取，不依赖任何私有接口。
 */
public class AlertParser {

    private static final String[][] PROVINCES = {
            {"内蒙古自治区", "内蒙古"}, {"广西壮族自治区", "广西"}, {"西藏自治区", "西藏"},
            {"宁夏回族自治区", "宁夏"}, {"新疆维吾尔自治区", "新疆"},
            {"香港特别行政区", "香港"}, {"澳门特别行政区", "澳门"},
            {"北京市", "北京"}, {"天津市", "天津"}, {"上海市", "上海"}, {"重庆市", "重庆"},
            {"河北省", "河北"}, {"山西省", "山西"}, {"辽宁省", "辽宁"}, {"吉林省", "吉林"},
            {"黑龙江省", "黑龙江"}, {"江苏省", "江苏"}, {"浙江省", "浙江"}, {"安徽省", "安徽"},
            {"福建省", "福建"}, {"江西省", "江西"}, {"山东省", "山东"}, {"河南省", "河南"},
            {"湖北省", "湖北"}, {"湖南省", "湖南"}, {"广东省", "广东"}, {"海南省", "海南"},
            {"四川省", "四川"}, {"贵州省", "贵州"}, {"云南省", "云南"}, {"陕西省", "陕西"},
            {"甘肃省", "甘肃"}, {"青海省", "青海"}, {"台湾省", "台湾"}
    };

    private static final Pattern POST_BLOCK = Pattern.compile(
            "<a class=\"post-link\" href=\"([^\"]+)\">\\s*<article class=\"post\">(.*?)</article>", Pattern.DOTALL);
    private static final Pattern TIME = Pattern.compile(
            "<div class=\"time\">([^<]+)<span[^>]*>([^<]*)</span>");
    private static final Pattern POST_TEXT = Pattern.compile(
            "<div class=\"post-text\">(.*?)</div>", Pattern.DOTALL);

    public static boolean isAlertText(String text) {
        if (text == null) return false;
        if (!text.contains("#儿童失踪紧急发布#")) return false;
        if (text.contains("#儿童失踪紧急发布[超话]#")) return false;
        return text.length() > 30;
    }

    public static List<AlertItem> parseList(String html) {
        List<AlertItem> out = new ArrayList<>();
        if (html == null) return out;
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        Matcher m = POST_BLOCK.matcher(html);
        Set<String> ids = new HashSet<>();
        while (m.find()) {
            String href = m.group(1);
            String block = m.group(2);
            Matcher tm = TIME.matcher(block);
            if (!tm.find()) continue;
            String timeStr = tm.group(1).trim();
            Matcher xm = POST_TEXT.matcher(block);
            if (!xm.find()) continue;
            String text = cleanText(xm.group(1));
            if (!isAlertText(text)) continue;

            AlertItem it = new AlertItem();
            it.url = href.startsWith("http") ? href : "https://www.sina.cn" + href;
            it.id = extractId(href, text);
            if (!ids.add(it.id)) continue;
            it.time = timeStr;
            try {
                Date d = fmt.parse(timeStr);
                if (d != null) it.timestamp = d.getTime();
            } catch (Exception ignored) {
            }
            it.text = text;
            fillFields(it);
            out.add(it);
        }
        out.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
        return out;
    }

    private static String extractId(String href, String text) {
        Matcher m = Pattern.compile("(\\d{6,})").matcher(href);
        if (m.find()) return m.group(1);
        return "h" + Math.abs(text.hashCode());
    }

    /** 填充姓名、年龄性别、地址、电话、地区等派生字段。 */
    public static void fillFields(AlertItem it) {
        String text = it.text == null ? "" : it.text;

        // 姓名
        String name = null;
        Matcher nm = Pattern.compile("急寻\\s*[：:]?\\s*([^，,。；;\\s\\[【]{2,8})").matcher(text);
        if (nm.find()) {
            name = nm.group(1).trim();
            if (name.contains("岁") || name.contains("走失") || name.length() < 2) name = null;
        }
        if (name == null) {
            Matcher n2 = Pattern.compile("走失人员姓名[：:]\\s*([^，,。；;\\s]{2,8})").matcher(text);
            if (n2.find()) name = n2.group(1).trim();
        }
        it.name = (name == null || name.isEmpty()) ? "一名儿童" : name;

        // 年龄 + 性别
        String age = "";
        String gender = "";
        Matcher am = Pattern.compile("(\\d+(?:\\.\\d+)?岁)\\s*(男孩|女孩|男童|女童|男|女)").matcher(text);
        if (am.find()) {
            age = am.group(1);
            gender = normGender(am.group(2));
        } else {
            Matcher a2 = Pattern.compile("(\\d+(?:\\.\\d+)?岁)").matcher(text);
            if (a2.find()) age = a2.group(1);
            Matcher g2 = Pattern.compile("(男孩|女孩|男童|女童)").matcher(text);
            if (g2.find()) gender = normGender(g2.group(1));
        }
        if (!age.isEmpty() && !gender.isEmpty()) it.ageGender = age + " · " + gender;
        else it.ageGender = age.isEmpty() ? gender : age;

        // 走失地点：标签之后、年龄之前的地址描述
        String addr = "";
        Matcher adm = Pattern.compile("#儿童失踪紧急发布#\\s*(?:undefined)?\\s*([^，,]{3,60}?)[，,]\\s*(?:\\d+(?:\\.\\d+)?岁|男孩|女孩|男童|女童|儿童)").matcher(text);
        if (adm.find()) {
            addr = adm.group(1).trim();
        } else {
            Matcher a3 = Pattern.compile("#儿童失踪紧急发布#\\s*(?:undefined)?\\s*([^，,\\n]{2,60})").matcher(text);
            if (a3.find()) addr = a3.group(1).trim();
        }
        it.address = addr;

        // 联系电话
        String phone = "";
        Matcher pm = Pattern.compile("(?:联系|电话|拨打)[：:]?\\s*(1[3-9]\\d{9}|0\\d{2,3}-?\\d{7,8})").matcher(text);
        if (pm.find()) {
            phone = pm.group(1);
        } else {
            Matcher pm2 = Pattern.compile("(?<!\\d)(1[3-9]\\d{9})(?!\\d)").matcher(text);
            if (pm2.find()) phone = pm2.group(1);
        }
        it.phone = phone;

        // 地区
        String[] pc = parseProvinceCity(addr);
        it.provinceNorm = pc[0];
        it.cityNorm = pc[1];
        if (!pc[0].isEmpty()) it.regionLabel = pc[1].isEmpty() ? pc[0] : pc[0] + " · " + pc[1];
        else it.regionLabel = "地区未识别";
    }

    private static String normGender(String g) {
        if (g == null) return "";
        return (g.contains("男")) ? "男孩" : "女孩";
    }

    /** 去除 HTML 标签、反转义实体、压缩空白。 */
    public static String cleanText(String html) {
        if (html == null) return "";
        String s = html.replaceAll("<br\\s*/?>", "\n").replaceAll("<[^>]+>", "");
        s = unescapeHtml(s);
        s = s.replace('\u200b', ' ').replace('\u00a0', ' ');
        s = s.replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        s = s.replaceAll("\\n\\s*\\n+", "\n");
        return s.trim();
    }

    public static String unescapeHtml(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&') {
                int semi = s.indexOf(';', i);
                if (semi > i && semi - i <= 10) {
                    String ent = s.substring(i + 1, semi);
                    String rep = null;
                    switch (ent) {
                        case "amp": rep = "&"; break;
                        case "quot": rep = "\""; break;
                        case "apos": rep = "'"; break;
                        case "lt": rep = "<"; break;
                        case "gt": rep = ">"; break;
                        case "nbsp": rep = " "; break;
                        default:
                            try {
                                if (ent.startsWith("#x") || ent.startsWith("#X")) {
                                    rep = new String(Character.toChars(Integer.parseInt(ent.substring(2), 16)));
                                } else if (ent.startsWith("#")) {
                                    rep = new String(Character.toChars(Integer.parseInt(ent.substring(1))));
                                }
                            } catch (Exception ignored) {
                            }
                    }
                    if (rep != null) {
                        sb.append(rep);
                        i = semi;
                        continue;
                    }
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /** 从详情页 HTML 中提取正文配图（儿童照片等），过滤头像和站点图标。 */
    public static List<String> parseDetailImages(String html) {
        Set<String> set = new LinkedHashSet<>();
        if (html == null) return new ArrayList<>();
        Matcher m = Pattern.compile("<img[^>]+(?:data-src|src)=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE).matcher(html);
        while (m.find()) {
            String u = unescapeHtml(m.group(1)).trim();
            if (!u.startsWith("http") && !u.startsWith("//")) continue;
            if (!u.contains("sinaimg.cn")) continue;
            if (u.contains("tva") || u.contains("/crop.") || u.contains("n.sinaimg.cn/default")) continue;
            if (u.startsWith("//")) u = "https:" + u;
            u = u.replace("http://", "https://");
            if (u.contains("sinaimg.cn/middle/")) u = u.replace("/middle/", "/mw690/");
            set.add(u);
            if (set.size() >= 6) break;
        }
        return new ArrayList<>(set);
    }

    /** 从详情页中提取更长的正文（若存在）。 */
    public static String parseDetailText(String html) {
        if (html == null) return "";
        Matcher xm = POST_TEXT.matcher(html);
        if (xm.find()) return cleanText(xm.group(1));
        return "";
    }

    /** 省份识别：返回 [规范省名(短), 规范市名]，无法识别时为空串。 */
    public static String[] parseProvinceCity(String address) {
        String prov = "";
        String city = "";
        if (address == null) return new String[]{"", ""};
        String a = address.replace(" ", "").replace("\u3000", "");
        String matchedFull = null;
        for (String[] p : PROVINCES) {
            if (a.startsWith(p[0])) { prov = p[1]; matchedFull = p[0]; break; }
        }
        if (prov.isEmpty()) {
            for (String[] p : PROVINCES) {
                if (a.startsWith(p[1])) { prov = p[1]; matchedFull = p[1]; break; }
            }
        }
        if (!prov.isEmpty() && matchedFull != null) {
            String rest = a.substring(matchedFull.length());
            Matcher cm = Pattern.compile("^(.{2,12}?(?:市|自治州|地区|盟))").matcher(rest);
            if (cm.find()) city = normalizeCity(cm.group(1));
        }
        return new String[]{prov, city};
    }

    public static String normalizeProvince(String s) {
        if (s == null) return "";
        String v = s.trim();
        for (String[] p : PROVINCES) {
            if (v.startsWith(p[1]) || v.startsWith(p[0])) return p[1];
        }
        return v.replace("省", "").replace("市", "");
    }

    public static String normalizeCity(String s) {
        if (s == null) return "";
        String v = s.trim();
        if (v.endsWith("市")) v = v.substring(0, v.length() - 1);
        return v;
    }
}
