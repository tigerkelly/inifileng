package utest;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import inifileng.IniFileNg;

public class Utest {

	public static void main(String[] args) {
		try {
			IniFileNg ini = new IniFileNg(new File("test.ini"));
			
			// Update a key/value pairs, given the Group and Site.
			ini.updateValue("GroupOne", "kelly", "address", "192.168.129.25");
			
			Map<String,String> newSiteKeys = new LinkedHashMap<>();
	        newSiteKeys.put("address",  "10.0.0.50");
	        newSiteKeys.put("port",     "554");
	        newSiteKeys.put("type",     "RTSP TCP");
	        newSiteKeys.put("user",     "admin");
	        newSiteKeys.put("password", "secret");
	        newSiteKeys.put("isCell",   "true");
	        
	        // Add a new Site to the group.
			ini.addSite("GroupOne", "Richard", newSiteKeys);
			
			// Save off the "GroupOne", "Wiles" key/value pairs
			LinkedHashMap<String, String> siteData = ini.getSite("GroupOne", "Wiles");
			
			// Delete Site Wiles
			ini.deleteSite("GroupOne", "Wiles");
			
			// Create a new site with the key/vaklue pairs from the Wiles site.
			ini.addSite("GroupOne", "Wiles2", siteData);
			
			// Print to stdout the new ining file.
			System.out.println(ini.getRawContent());
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

}
