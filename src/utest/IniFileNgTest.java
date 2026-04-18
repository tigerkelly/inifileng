package utest;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import inifileng.IniFileNg;

/**
 * Manual test / demo for IniNg.
 * Run with: javac -d out src/main/java/com/inijng/IniNg.java src/test/java/com/inijng/IniNgTest.java
 *            java -cp out com.inijng.IniNgTest
 */
public class IniFileNgTest {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws Exception {

        // ----------------------------------------------------------------
        // 1.  Write the sample .ini to a temp file and load it
        // ----------------------------------------------------------------
        String sample =
            "# IniNg - Ini Next Gen\n" +
            "#\n" +
            "\n" +
            "{GroupOne}\t\t\t; Group One\n" +
            "\t[kelly]\t\t\t\t\t\t; Site kelly\n" +
            "\t\taddress = 192.168.128.23\n" +
            "\t\tport = 8554\n" +
            "\t\ttype = RTSP TCP\n" +
            "\t\tuser = root\n" +
            "\t\tpassword = agilemesh1\n" +
            "\t\tisCell = false\n" +
            "\t[End]\n" +
            "\t[Wiles]\t\t\t; Site Wiles\n" +
            "\t\taddress = 192.168.128.24\n" +
            "\t\tport = 554\n" +
            "\t\ttype = RTSP UDP\n" +
            "\t\tuser = root\n" +
            "\t\tpassword = agilemesh1\n" +
            "\t\tisCell = false\n" +
            "\t[End]\n" +
            "{End}\n" +
            "\n" +
            "{GroupTwo}\t\t\t; Group Two\n" +
            "\t[MegaPixel]\t\t\t\t\t\t; Site MegaPixel\n" +
            "\t\taddress = 192.168.129.33\t; IP Address\n" +
            "\t\tport = 8554\n" +
            "\t\ttype = RTSP TCP\n" +
            "\t\tuser = root\n" +
            "\t\tpassword = agilemesh1\n" +
            "\t\tisCell = false\n" +
            "\t[End]\n" +
            "\t[Viper]\t\t\t\t\t\t; Site Viper\n" +
            "\t\taddress = 192.168.129.66\n" +
            "\t\tport = 6000\n" +
            "\t\ttype = Java CV\n" +
            "\t\tuser = root\n" +
            "\t\tpassword = agilemesh1\n" +
            "\t\tisCell = false\n" +
            "\t[End]\n" +
            "{End}\n";

        File tmp = File.createTempFile("inijng_test_", ".ini");
        tmp.deleteOnExit();
        Files.write(tmp.toPath(), sample.getBytes());

        IniFileNg ini = new IniFileNg(tmp.getAbsolutePath());

        section("GET SITE TESTS");

        LinkedHashMap<String, String> kellyMap = ini.getSite("GroupOne", "kelly");
        assertTrue("getSite not null",         kellyMap != null);
        assertTrue("getSite key count",        kellyMap.size() == 6);
        assertTrue("getSite address",          "192.168.128.23".equals(kellyMap.get("address")));
        assertTrue("getSite port",             "8554"           .equals(kellyMap.get("port")));
        assertTrue("getSite type",             "RTSP TCP"       .equals(kellyMap.get("type")));
        assertTrue("getSite isCell",           "false"          .equals(kellyMap.get("isCell")));
        // Insertion order preserved
        List<String> kellyKeys = new ArrayList<>(kellyMap.keySet());
        assertTrue("getSite order first",      "address".equals(kellyKeys.get(0)));
        assertTrue("getSite order last",       "isCell" .equals(kellyKeys.get(5)));
        // Inline comment stripped (MegaPixel address has "; IP Address")
        LinkedHashMap<String, String> mpMap = ini.getSite("GroupTwo", "MegaPixel");
        assertTrue("getSite inline comment stripped", "192.168.129.33".equals(mpMap.get("address")));
        // Missing group/site returns null
        assertTrue("getSite missing site",  ini.getSite("GroupOne", "Ghost") == null);
        assertTrue("getSite missing group", ini.getSite("NoGroup",  "kelly") == null);

        section("READ TESTS");

        // listGroups
        List<String> groups = ini.listGroups();
        assertTrue("listGroups size", groups.size() == 2);
        assertTrue("listGroups contains GroupOne", groups.contains("GroupOne"));
        assertTrue("listGroups contains GroupTwo", groups.contains("GroupTwo"));

        // listSites
        List<String> sites = ini.listSites("GroupOne");
        assertTrue("listSites GroupOne size", sites.size() == 2);
        assertTrue("listSites contains kelly",  sites.contains("kelly"));
        assertTrue("listSites contains Wiles",  sites.contains("Wiles"));

        // listKeys
        List<String> keys = ini.listKeys("GroupOne", "kelly");
        assertTrue("listKeys kelly size", keys.size() == 6);

        // getValue
        assertTrue("getValue address kelly",   "192.168.128.23".equals(ini.getValue("GroupOne","kelly","address")));
        assertTrue("getValue port Wiles",      "554"            .equals(ini.getValue("GroupOne","Wiles","port")));
        assertTrue("getValue type MegaPixel",  "RTSP TCP"       .equals(ini.getValue("GroupTwo","MegaPixel","type")));
        // Inline comment stripped
        assertTrue("getValue address MegaPixel", "192.168.129.33".equals(ini.getValue("GroupTwo","MegaPixel","address")));

        // Missing
        assertTrue("getValue missing key",     ini.getValue("GroupOne","kelly","missing") == null);
        assertTrue("getValue missing site",    ini.getValue("GroupOne","NoSite","address") == null);
        assertTrue("getValue missing group",   ini.getValue("NoGroup","kelly","address") == null);

        // exists helpers
        assertTrue("groupExists GroupOne",     ini.groupExists("GroupOne"));
        assertTrue("groupExists missing",      !ini.groupExists("Nope"));
        assertTrue("siteExists kelly",         ini.siteExists("GroupOne","kelly"));
        assertTrue("siteExists missing",       !ini.siteExists("GroupOne","Ghost"));
        assertTrue("keyExists port",           ini.keyExists("GroupTwo","Viper","port"));
        assertTrue("keyExists missing",        !ini.keyExists("GroupTwo","Viper","xyz"));

        // ----------------------------------------------------------------
        section("UPDATE TESTS");
        // ----------------------------------------------------------------

        boolean upd = ini.updateValue("GroupOne", "kelly", "port", "9999");
        assertTrue("updateValue returns true",  upd);
        assertTrue("updateValue new value",     "9999".equals(ini.getValue("GroupOne","kelly","port")));
        // Other keys untouched
        assertTrue("updateValue other key ok",  "192.168.128.23".equals(ini.getValue("GroupOne","kelly","address")));

        boolean updMissing = ini.updateValue("GroupOne", "kelly", "noKey", "x");
        assertTrue("updateValue missing key returns false", !updMissing);

        // ----------------------------------------------------------------
        section("ADD KEY TESTS");
        // ----------------------------------------------------------------

        boolean added = ini.addKey("GroupOne", "Wiles", "timeout", "30");
        assertTrue("addKey returns true",       added);
        assertTrue("addKey value readable",     "30".equals(ini.getValue("GroupOne","Wiles","timeout")));
        assertTrue("addKey existing keys intact","192.168.128.24".equals(ini.getValue("GroupOne","Wiles","address")));

        boolean addDup = ini.addKey("GroupOne", "Wiles", "timeout", "99");
        assertTrue("addKey duplicate returns false", !addDup);
        assertTrue("addKey duplicate unchanged",     "30".equals(ini.getValue("GroupOne","Wiles","timeout")));

        // ----------------------------------------------------------------
        section("ADD SITE TESTS");
        // ----------------------------------------------------------------

        Map<String,String> newSiteKeys = new LinkedHashMap<>();
        newSiteKeys.put("address",  "10.0.0.50");
        newSiteKeys.put("port",     "554");
        newSiteKeys.put("type",     "RTSP TCP");
        newSiteKeys.put("user",     "admin");
        newSiteKeys.put("password", "secret");
        newSiteKeys.put("isCell",   "true");

        boolean addedSite = ini.addSite("GroupTwo", "NewCam", newSiteKeys);
        assertTrue("addSite returns true",    addedSite);
        assertTrue("addSite address",         "10.0.0.50".equals(ini.getValue("GroupTwo","NewCam","address")));
        assertTrue("addSite port",            "554"       .equals(ini.getValue("GroupTwo","NewCam","port")));
        assertTrue("addSite isCell",          "true"      .equals(ini.getValue("GroupTwo","NewCam","isCell")));
        // original sites still intact
        assertTrue("addSite original intact", "6000".equals(ini.getValue("GroupTwo","Viper","port")));

        List<String> g2sites = ini.listSites("GroupTwo");
        assertTrue("addSite site count",      g2sites.size() == 3);

        boolean addDupSite = ini.addSite("GroupTwo", "NewCam", new LinkedHashMap<>());
        assertTrue("addSite duplicate returns false", !addDupSite);

        // ----------------------------------------------------------------
        section("ADD GROUP TESTS");
        // ----------------------------------------------------------------

        boolean addedGroup = ini.addGroup("GroupThree");
        assertTrue("addGroup returns true",   addedGroup);
        assertTrue("addGroup exists",         ini.groupExists("GroupThree"));
        assertTrue("addGroup dup returns false", !ini.addGroup("GroupThree"));

        // Add a site to the new group
        Map<String,String> g3keys = new LinkedHashMap<>();
        g3keys.put("address","172.16.0.5");
        g3keys.put("port","8080");
        assertTrue("addSite to new group",    ini.addSite("GroupThree","Alpha", g3keys));
        assertTrue("addSite to new group val","172.16.0.5".equals(ini.getValue("GroupThree","Alpha","address")));

        // ----------------------------------------------------------------
        section("RENAME TESTS");
        // ----------------------------------------------------------------

        assertTrue("renameSite",     ini.renameSite("GroupOne","kelly","KellyRenamed"));
        assertTrue("renameSite val", "9999".equals(ini.getValue("GroupOne","KellyRenamed","port")));
        assertTrue("renameGroup",    ini.renameGroup("GroupOne","GroupOneRenamed"));
        assertTrue("renameGroup val","9999".equals(ini.getValue("GroupOneRenamed","KellyRenamed","port")));

        // ----------------------------------------------------------------
        section("DELETE TESTS");
        // ----------------------------------------------------------------

        // Delete a key
        assertTrue("deleteKey returns true",   ini.deleteKey("GroupOneRenamed","KellyRenamed","user"));
        assertTrue("deleteKey gone",           ini.getValue("GroupOneRenamed","KellyRenamed","user") == null);
        assertTrue("deleteKey others intact",  "9999".equals(ini.getValue("GroupOneRenamed","KellyRenamed","port")));
        assertTrue("deleteKey missing ret false", !ini.deleteKey("GroupOneRenamed","KellyRenamed","user"));

        // Delete a site
        assertTrue("deleteSite returns true",  ini.deleteSite("GroupTwo","NewCam"));
        assertTrue("deleteSite gone",          !ini.siteExists("GroupTwo","NewCam"));
        assertTrue("deleteSite others intact", ini.siteExists("GroupTwo","Viper"));
        assertTrue("deleteSite count",         ini.listSites("GroupTwo").size() == 2);

        // Delete a group
        assertTrue("deleteGroup returns true", ini.deleteGroup("GroupThree"));
        assertTrue("deleteGroup gone",         !ini.groupExists("GroupThree"));
        assertTrue("deleteGroup other intact", ini.groupExists("GroupTwo"));
        assertTrue("deleteGroup ret false",    !ini.deleteGroup("GroupThree"));

        // ----------------------------------------------------------------
        section("SAVE & RELOAD TESTS");
        // ----------------------------------------------------------------

        File out = File.createTempFile("inijng_out_", ".ini");
        out.deleteOnExit();
        ini.save(out.getAbsolutePath());

        IniFileNg reloaded = new IniFileNg(out.getAbsolutePath());
        assertTrue("reload group",   reloaded.groupExists("GroupOneRenamed"));
        assertTrue("reload val",     "9999".equals(reloaded.getValue("GroupOneRenamed","KellyRenamed","port")));
        assertTrue("reload no group",!reloaded.groupExists("GroupThree"));
        assertTrue("reload Wiles timeout","30".equals(reloaded.getValue("GroupOneRenamed","Wiles","timeout")));

        // ----------------------------------------------------------------
        System.out.println("\n==============================================");
        System.out.printf("  Results: %d passed, %d failed%n", passed, failed);
        System.out.println("==============================================");
        if (failed > 0) System.exit(1);
    }

    // -----------------------------------------------------------------------
    static void section(String title) {
        System.out.println("\n--- " + title + " ---");
    }

    static void assertTrue(String label, boolean condition) {
        if (condition) {
            System.out.println("  PASS  " + label);
            passed++;
        } else {
            System.out.println("  FAIL  " + label);
            failed++;
        }
    }
}
