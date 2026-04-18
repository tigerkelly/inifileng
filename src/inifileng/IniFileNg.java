package inifileng;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * IniNg - Ini Next Generation
 *
 * Reads an IniNg-format .ini file into memory as a raw String, then uses
 * string search-and-replace to perform all create / update / delete operations,
 * preserving comments, whitespace, and original formatting exactly.
 *
 * Format supported:
 *
 *   {GroupName}          ; optional comment
 *       [SiteName1]       ; optional comment
 *           address = 192.168.129.33  ; optional inline comment
 *           port = 8554
 *           type = RTSP TCP
 *           user = root
 *           password = agilemesh1
 *       [End]
 *       [SiteName2]       ; optional comment
 *           address = 192.168.129.25  ; optional inline comment
 *           port = 554
 *           type = RTSP UDP
 *           user = root
 *           password = agilemesh1
 *       [End]
 *   {End}
 *   
 *   This solves a problem I have had with the IniFile program I wrote.
 *   In the old IniFile version it would look like this.
 *   [GroupName]
 *   	siteName1 = 1921.68.129.33,8554,RTSP TCP,root,agilemesh1
 *   	siteName2 = 1921.68.129.25,8554,RTSP UDP,root,agilemesh1
 *   [End]
 *   
 *   The comma separated value list for siteName would have to be order specific to work
 *   and now I can name each part of the values.
 */
public class IniFileNg {

    // -----------------------------------------------------------------------
    // Internal state – one String holds the whole file
    // -----------------------------------------------------------------------
    private String content;

    // -----------------------------------------------------------------------
    // Construction / I/O
    // -----------------------------------------------------------------------

    /** Create an empty IniNg document. */
    public IniFileNg() {
        this.content = "";
    }

    /** Load from a file path. */
    public IniFileNg(String filePath) throws IOException {
        load(filePath);
    }

    /** Load from a File. */
    public IniFileNg(File file) throws IOException {
        load(file.getAbsolutePath());
    }

    /** Replace internal content with the text of the given file. */
    public void load(String filePath) throws IOException {
        this.content = new String(Files.readAllBytes(Paths.get(filePath)));
    }

    /** Save current content to a file. */
    public void save(String filePath) throws IOException {
        Files.write(Paths.get(filePath), content.getBytes());
    }

    /** Return the raw file content (useful for debugging / testing). */
    public String getRawContent() {
        return content;
    }

    /** Replace the entire raw content (advanced use). */
    public void setRawContent(String content) {
        this.content = content;
    }

    // -----------------------------------------------------------------------
    // READ
    // -----------------------------------------------------------------------

    /**
     * Return the value of key inside [site] inside {group}, or null if not found.
     * Inline comments (text after an un-quoted semicolon) are stripped.
     */
    public String getValue(String group, String site, String key) {
        String siteBlock = extractSiteBlock(group, site);
        if (siteBlock == null) return null;

        Pattern p = Pattern.compile(
                "^[ \\t]*" + Pattern.quote(key) + "[ \\t]*=[ \\t]*([^;\\r\\n]*)",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(siteBlock);
        if (!m.find()) return null;
        return m.group(1).trim();
    }

    /** List all group names (everything between { and }). */
    public List<String> listGroups() {
        List<String> groups = new ArrayList<>();
        Pattern p = Pattern.compile("^\\{(\\w+)\\}", Pattern.MULTILINE);
        Matcher m = p.matcher(content);
        while (m.find()) {
            String name = m.group(1);
            if (!name.equalsIgnoreCase("End")) groups.add(name);
        }
        return groups;
    }

    /** List all site names inside a group. */
    public List<String> listSites(String group) {
        List<String> sites = new ArrayList<>();
        String groupBlock = extractGroupBlock(group);
        if (groupBlock == null) return sites;

        Pattern p = Pattern.compile("^[ \\t]*\\[(\\w+)\\]", Pattern.MULTILINE);
        Matcher m = p.matcher(groupBlock);
        while (m.find()) {
            String name = m.group(1);
            if (!name.equalsIgnoreCase("End")) sites.add(name);
        }
        return sites;
    }

    /** List all key names inside a site. */
    public List<String> listKeys(String group, String site) {
        List<String> keys = new ArrayList<>();
        String siteBlock = extractSiteBlock(group, site);
        if (siteBlock == null) return keys;

        Pattern p = Pattern.compile("^[ \\t]*(\\w+)[ \\t]*=", Pattern.MULTILINE);
        Matcher m = p.matcher(siteBlock);
        while (m.find()) keys.add(m.group(1));
        return keys;
    }

    /**
     * Return all key/value pairs for [site] inside {group} as a LinkedHashMap,
     * preserving the order they appear in the file.
     * Inline comments are stripped from values, matching the behaviour of getValue().
     * Returns null if the group or site does not exist.
     */
    public LinkedHashMap<String, String> getSite(String group, String site) {
        String siteBlock = extractSiteBlock(group, site);
        if (siteBlock == null) return null;

        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        Pattern p = Pattern.compile(
                "^[ \\t]*(\\w+)[ \\t]*=[ \\t]*([^;\\r\\n]*)",
                Pattern.MULTILINE);
        Matcher m = p.matcher(siteBlock);
        while (m.find()) {
            map.put(m.group(1), m.group(2).trim());
        }
        return map;
    }

    /** Return true if the group exists. */
    public boolean groupExists(String group) {
        return extractGroupBlock(group) != null;
    }

    /** Return true if the site exists within the group. */
    public boolean siteExists(String group, String site) {
        return extractSiteBlock(group, site) != null;
    }

    /** Return true if the key exists within the site. */
    public boolean keyExists(String group, String site, String key) {
        return getValue(group, site, key) != null;
    }

    // -----------------------------------------------------------------------
    // UPDATE (key value)
    // -----------------------------------------------------------------------

    /**
     * Update an existing key's value inside [site] inside {group}.
     * The rest of the line (including any inline comment) is preserved.
     *
     * @return true if the key was found and updated, false otherwise.
     */
    public boolean updateValue(String group, String site, String key, String newValue) {
        // We locate the site block, replace just the value portion, then stitch back.
        int[] siteRange = findSiteRange(group, site);
        if (siteRange == null) return false;

        String before    = content.substring(0, siteRange[0]);
        String siteBlock = content.substring(siteRange[0], siteRange[1]);
        String after     = content.substring(siteRange[1]);

        // Step 1: capture everything on the key's line after "key = "
        // Group 1 = indent + "key = "
        // Group 2 = rest of line content (value + optional whitespace + optional ; comment)
        // Group 3 = line ending (\r\n or \n)
        Pattern p = Pattern.compile(
                "(^[ \\t]*" + Pattern.quote(key) + "[ \\t]*=[ \\t]*)([^\\r\\n]*)(\\r?\\n?)",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(siteBlock);
        if (!m.find()) return false;

        // Step 2: split the rest-of-line into value and trailing "  ; comment" parts
        // so we can replace only the value and leave the comment+whitespace intact.
        String restOfLine = m.group(2); // e.g. "192.168.129.33\t; IP Address"
        Pattern splitPat  = Pattern.compile("^(.*?)([ \\t]*;.*|)$", Pattern.DOTALL);
        Matcher sm        = splitPat.matcher(restOfLine);
        sm.matches(); // always matches
        String trailingComment = sm.group(2); // e.g. "\t; IP Address"  (may be empty)

        String updated = m.replaceFirst(
                "$1" + Matcher.quoteReplacement(newValue + trailingComment) + "$3");
        content = before + updated + after;
        return true;
    }

    // -----------------------------------------------------------------------
    // CREATE
    // -----------------------------------------------------------------------

    /**
     * Add a new key=value line at the end of [site] (before its [End]).
     * If the key already exists the call is a no-op (use updateValue instead).
     *
     * @return true if added, false if key already exists or site not found.
     */
    public boolean addKey(String group, String site, String key, String value) {
        if (keyExists(group, site, key)) return false;

        int[] siteRange = findSiteRange(group, site);
        if (siteRange == null) return false;

        String before    = content.substring(0, siteRange[0]);
        String siteBlock = content.substring(siteRange[0], siteRange[1]);
        String after     = content.substring(siteRange[1]);

        // Insert before the closing [End]
        Pattern endPat = Pattern.compile("([ \\t]*\\[End\\])", Pattern.CASE_INSENSITIVE);
        Matcher em = endPat.matcher(siteBlock);
        if (!em.find()) return false;

        String indent      = detectKeyIndent(siteBlock);
        String newLine     = indent + key + " = " + value + "\n";
        String updatedSite = siteBlock.substring(0, em.start())
                           + newLine
                           + siteBlock.substring(em.start());
        content = before + updatedSite + after;
        return true;
    }

    /**
     * Add a new [site] block at the end of {group} (before its {End}).
     * Keys is a LinkedHashMap so insertion order is preserved.
     *
     * @return true if added, false if site already exists or group not found.
     */
    public boolean addSite(String group, String site, Map<String, String> keys) {
        if (siteExists(group, site)) return false;

        int[] groupRange = findGroupRange(group);
        if (groupRange == null) return false;

        String before      = content.substring(0, groupRange[0]);
        String groupBlock  = content.substring(groupRange[0], groupRange[1]);
        String after       = content.substring(groupRange[1]);

        // Insert before closing {End}
        Pattern endPat = Pattern.compile("([ \\t]*\\{End\\})", Pattern.CASE_INSENSITIVE);
        Matcher em = endPat.matcher(groupBlock);
        if (!em.find()) return false;

        String siteIndent = detectSiteIndent(groupBlock);
        String keyIndent  = siteIndent + "\t";

        StringBuilder sb = new StringBuilder();
        sb.append(siteIndent).append("[").append(site).append("]\n");
        for (Map.Entry<String, String> e : keys.entrySet()) {
            sb.append(keyIndent).append(e.getKey()).append(" = ").append(e.getValue()).append("\n");
        }
        sb.append(siteIndent).append("[End]\n");

        String updatedGroup = groupBlock.substring(0, em.start())
                            + sb
                            + groupBlock.substring(em.start());
        content = before + updatedGroup + after;
        return true;
    }

    /**
     * Add a new {group} block at the end of the file.
     *
     * @return true if added, false if group already exists.
     */
    public boolean addGroup(String group) {
        if (groupExists(group)) return false;

        String newBlock = "\n{" + group + "}\n{End}\n";
        content = content + newBlock;
        return true;
    }

    // -----------------------------------------------------------------------
    // DELETE
    // -----------------------------------------------------------------------

    /**
     * Remove a single key line from [site] inside {group}.
     *
     * @return true if removed, false if not found.
     */
    public boolean deleteKey(String group, String site, String key) {
        int[] siteRange = findSiteRange(group, site);
        if (siteRange == null) return false;

        String before    = content.substring(0, siteRange[0]);
        String siteBlock = content.substring(siteRange[0], siteRange[1]);
        String after     = content.substring(siteRange[1]);

        Pattern p = Pattern.compile(
                "^[ \\t]*" + Pattern.quote(key) + "[ \\t]*=.*\\r?\\n",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(siteBlock);
        if (!m.find()) return false;

        content = before + m.replaceFirst("") + after;
        return true;
    }

    /**
     * Remove an entire [site] block (including its [End]) from {group}.
     *
     * @return true if removed, false if not found.
     */
    public boolean deleteSite(String group, String site) {
        int[] groupRange = findGroupRange(group);
        if (groupRange == null) return false;

        String before     = content.substring(0, groupRange[0]);
        String groupBlock = content.substring(groupRange[0], groupRange[1]);
        String after      = content.substring(groupRange[1]);

        Pattern p = Pattern.compile(
                "[ \\t]*\\[" + Pattern.quote(site) + "\\][^\\[\\{]*?[ \\t]*\\[End\\]\\r?\\n?",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(groupBlock);
        if (!m.find()) return false;

        content = before + m.replaceFirst("") + after;
        return true;
    }

    /**
     * Remove an entire {group} block (including its {End}).
     *
     * @return true if removed, false if not found.
     */
    public boolean deleteGroup(String group) {
        Pattern p = Pattern.compile(
                "\\{" + Pattern.quote(group) + "\\}[^\\{]*?\\{End\\}\\r?\\n?",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(content);
        if (!m.find()) return false;

        content = m.replaceFirst("");
        return true;
    }

    // -----------------------------------------------------------------------
    // RENAME helpers (bonus)
    // -----------------------------------------------------------------------

    /** Rename a group header (does NOT rename the matching {End}). */
    public boolean renameGroup(String oldName, String newName) {
        Pattern p = Pattern.compile(
                "\\{" + Pattern.quote(oldName) + "\\}",
                Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(content);
        if (!m.find()) return false;
        content = m.replaceFirst("{" + newName + "}");
        return true;
    }

    /** Rename a site header within a group (does NOT rename the matching [End]). */
    public boolean renameSite(String group, String oldSite, String newSite) {
        int[] groupRange = findGroupRange(group);
        if (groupRange == null) return false;

        String before     = content.substring(0, groupRange[0]);
        String groupBlock = content.substring(groupRange[0], groupRange[1]);
        String after      = content.substring(groupRange[1]);

        Pattern p = Pattern.compile(
                "([ \\t]*)\\[" + Pattern.quote(oldSite) + "\\]",
                Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(groupBlock);
        if (!m.find()) return false;

        content = before + m.replaceFirst("$1[" + newSite + "]") + after;
        return true;
    }

    // -----------------------------------------------------------------------
    // Private helpers – block extraction
    // -----------------------------------------------------------------------

    private String extractGroupBlock(String group) {
        int[] r = findGroupRange(group);
        return r == null ? null : content.substring(r[0], r[1]);
    }

    private String extractSiteBlock(String group, String site) {
        int[] r = findSiteRange(group, site);
        return r == null ? null : content.substring(r[0], r[1]);
    }

    /**
     * Find the character range [start, end) of the {group}…{End} block.
     * start = index of '{', end = index just after the line containing {End}.
     */
    private int[] findGroupRange(String group) {
        Pattern open = Pattern.compile(
                "^[ \\t]*\\{" + Pattern.quote(group) + "\\}[^\\r\\n]*\\r?\\n",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher m = open.matcher(content);
        if (!m.find()) return null;

        int start = m.start();
        // Find the matching {End} – simple first-occurrence approach
        // (works for non-nested groups as per the spec)
        Pattern close = Pattern.compile(
                "^[ \\t]*\\{End\\}[^\\r\\n]*\\r?\\n?",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher cm = close.matcher(content);
        cm.region(m.end(), content.length());
        if (!cm.find()) return null;

        return new int[]{ start, cm.end() };
    }

    /**
     * Find the character range [start, end) of the [site]…[End] block
     * that lives inside {group}.
     */
    private int[] findSiteRange(String group, String site) {
        int[] gr = findGroupRange(group);
        if (gr == null) return null;

        String groupBlock = content.substring(gr[0], gr[1]);

        Pattern open = Pattern.compile(
                "^[ \\t]*\\[" + Pattern.quote(site) + "\\][^\\r\\n]*\\r?\\n",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher m = open.matcher(groupBlock);
        if (!m.find()) return null;

        Pattern close = Pattern.compile(
                "^[ \\t]*\\[End\\][^\\r\\n]*\\r?\\n?",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
        Matcher cm = close.matcher(groupBlock);
        cm.region(m.end(), groupBlock.length());
        if (!cm.find()) return null;

        int absStart = gr[0] + m.start();
        int absEnd   = gr[0] + cm.end();
        return new int[]{ absStart, absEnd };
    }

    // -----------------------------------------------------------------------
    // Indent detection helpers
    // -----------------------------------------------------------------------

    private String detectSiteIndent(String groupBlock) {
        Pattern p = Pattern.compile("^([ \\t]*)\\[\\w+\\]", Pattern.MULTILINE);
        Matcher m = p.matcher(groupBlock);
        return m.find() ? m.group(1) : "\t";
    }

    private String detectKeyIndent(String siteBlock) {
        Pattern p = Pattern.compile("^([ \\t]*)\\w+[ \\t]*=", Pattern.MULTILINE);
        Matcher m = p.matcher(siteBlock);
        return m.find() ? m.group(1) : "\t\t";
    }
}