/*
 * (C) Copyright 2015 by fr3ts0n <erwin.scheuch-heilig@gmx.at>
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as
 * published by the Free Software Foundation; either version 2 of
 * the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston,
 * MA 02111-1307 USA
 */

package com.fr3ts0n.ecu;

import com.fr3ts0n.ecu.prot.obd.Messages;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Vector;
import java.util.logging.Logger;

/**
 * Collection of all known data items:
 * <pre>
 * The data structure looks as follows:
 * Service -- PID -- EcuDataItem
 *         |      |- EcuDataItem
 *         |      |- ...
 * ...     |- PID -- EcuDataItem
 *         |      |- ...
 *         |- ... -- ...
 * Service ...
 * </pre>
 *
 * @author erwin
 */
public class EcuDataItems extends HashMap<Integer, HashMap<Integer, Vector<EcuDataItem>>>
{
	/**
	 * SerialVersion UID
	 */
	private static final long serialVersionUID = 5525561909111851836L;

	/**
	 * CSV field positions
	 */
	enum FLD
	{
		SVC,
		PID,
		OFS,
		LEN,
		BIT_OFS,
		BIT_LEN,
		BIT_MASK,
		FORMULA,
		FORMAT,
		MIN,
		MAX,
		UPDATE_MIN,
		MNEMONIC,
		LABEL,
		DESCRIPTION,
		NUMBEROFFIELDS
	}

	// set of all conversions
	public static EcuConversions cnv;
	// the data logger
	private static final Logger log = Logger.getLogger("data.items");
	// map of MNEMONIC data item
	public static final HashMap<String, EcuDataItem> byMnemonic = new HashMap<>();

	/**
	 * Create data items from default CSV pidResource files
	 * (prot/obd/res/pids.csv, prot/obd/res/conversions.csv)
	 */
	public EcuDataItems()
	{
		this("prot/obd/res/pids.csv",
		     "prot/obd/res/conversions.csv",
		     "com.fr3ts0n.ecu.prot.obd.res.messages");
	}

	/**
	 * Create data items from CSV pidResource file
	 *
	 * @param pidResource        resource file for PIDs (csv)
	 * @param conversionResource resource file for conversions (csv)
	 */
	public EcuDataItems(String pidResource, String conversionResource, String resourceBundleName)
	{
		Messages.init(resourceBundleName);
		cnv = new EcuConversions(conversionResource);
		loadFromResource(pidResource);
	}

	/**
	 * read data from resource file into data structure
	 *
	 * @param resource the resource file (csv)
	 */
	private void loadFromResource(String resource)
	{
		try
		{
			loadFromStream(getClass().getResource(resource).openStream());
		}
		catch (IOException e)
		{
			e.printStackTrace();
		}
	}

	/**
	 * read data from input stream (csv) into data structure
	 *
	 * @param inStr the csv input stream
	 */
	public void loadFromStream(InputStream inStr)
	{
		BufferedReader rdr;
		String currLine;
		String[] params;
		Conversion[] currCnvSet;
		EcuDataItem newItm;
		int line = 0;
		try
		{
			rdr = new BufferedReader(new InputStreamReader(inStr));
			// loop through all lines of the file ...
			while ((currLine = rdr.readLine()) != null)
			{
				// ignore first line
				if (++line == 1 || currLine.startsWith("#")) //$NON-NLS-1$
				{
					continue;
				}
				// repalce all optional quotes from CSV code list
				currLine = currLine.replaceAll("\"", ""); //$NON-NLS-1$ //$NON-NLS-2$
				// split CSV line into parameters
				params = currLine.split("\t"); //$NON-NLS-1$

				currCnvSet = cnv.get(params[FLD.FORMULA.ordinal()]);
				if (currCnvSet == null)
				{
					log.warning("Conversion not found: " + params[FLD.FORMULA.ordinal()] + " " + currLine); //$NON-NLS-1$ //$NON-NLS-2$
				}
				// try to use MIN/MAX values from CSV
				Float minVal = null;
				Float maxVal = null;
				try {	minVal = Float.parseFloat(params[FLD.MIN.ordinal()]);	}
				catch(NumberFormatException ex) {	/* ignore */ }
				try {	maxVal = Float.parseFloat(params[FLD.MAX.ordinal()]);	}
				catch(NumberFormatException e) { /* ignore */	}

				long updateVal = 0;
				try {	updateVal = Long.parseLong(params[FLD.UPDATE_MIN.ordinal()]);	}
				catch(NumberFormatException ex) { updateVal = 0; }

				String label = Messages.getString(params[FLD.MNEMONIC.ordinal()],
				                                  params[FLD.LABEL.ordinal()]);
				// create linear conversion
				newItm = new EcuDataItem(Integer.decode(params[FLD.PID.ordinal()]),
										 Integer.parseInt(params[FLD.OFS.ordinal()]),
										 Integer.parseInt(params[FLD.LEN.ordinal()]),
									     Integer.parseInt(params[FLD.BIT_OFS.ordinal()]),
									     Integer.parseInt(params[FLD.BIT_LEN.ordinal()]),
										 Long.decode(params[FLD.BIT_MASK.ordinal()]),
									     currCnvSet,
										 params[FLD.FORMAT.ordinal()],
										 minVal,
										 maxVal,
										 updateVal,
										 label,
					                     params[FLD.MNEMONIC.ordinal()]);

				// Add item to mnemonic map
				byMnemonic.put(params[FLD.MNEMONIC.ordinal()], newItm);

				// enter data item for all specified services
				String[] services = params[FLD.SVC.ordinal()].split(","); //$NON-NLS-1$
				for (String service : services)
				{
					int svcId = Integer.decode(service);
					appendItemToService(svcId, newItm);
				}
			}
			rdr.close();
		} catch (IOException e)
		{
			e.printStackTrace();
		}
	}

	/**
	 * get all data items for selected service and PID
	 *
	 * @param service service to search data items for
	 * @param pid     pid to search data items for
	 * @return Vector to data items - or null if no data items exist
	 */
	public Vector<EcuDataItem> getPidDataItems(int service, int pid)
	{
		Vector<EcuDataItem> currVec = null;
		HashMap<Integer, Vector<EcuDataItem>> currSvc = get(service);
		if (currSvc != null)
		{
			currVec = currSvc.get(pid);
		}
		return (currVec);
	}

	/**
	 * get all data items for selected service
	 *
	 * @param service service to search data items for
	 * @return Vector to data items - or null if no data items exist
	 */
	public Vector<EcuDataItem> getSvcDataItems(int service)
	{
		Vector<EcuDataItem> result = new Vector<>();
		HashMap<Integer, Vector<EcuDataItem>> currSvc = get(service);
		if (currSvc != null)
		{
			for (Vector<EcuDataItem> currVec : currSvc.values())
			{
				result.addAll(currVec);
			}
		}
		return (result);
	}

	/**
	 * Notify about a change of conversion factors
	 *
	 * - Updates MIN/MAX range of all items using specified conversion
	 *
	 * @param conversion Conversion which notifies changes
	 */
	protected static void notifyConversionChange(NumericConversion conversion)
	{
		// Loop through all items ...
		for (EcuDataItem item : byMnemonic.values())
		{
			// If item uses specified conversion ...
			if(item.cnv[EcuDataItem.cnvSystem] == conversion)
			{
				// update MIN/MAX limits of item
				item.updateLimits(null, null);
			}
		}
	}

	/**
	 * append new data item to specified service
	 *
	 * @param service service to add item to
	 * @param newItem EcuDataItem to be added
	 */
	public void appendItemToService(int service, EcuDataItem newItem)
	{
		// check if service existes already
		HashMap<Integer, Vector<EcuDataItem>> currSvc = get(service);
		// if not - create it
		if (currSvc == null)
		{
			currSvc = new HashMap<>();
			log.finer("+SVC: " + service + " - " + currSvc); //$NON-NLS-1$ //$NON-NLS-2$
		}

		// check if item list exists for current PID
		Vector<EcuDataItem> currVec = currSvc.get(newItem.pid);
		// if not -- create it
		if (currVec == null)
		{
			currVec = new Vector<>();
			log.finer("+PID: " + newItem.pid + " - " + currVec); //$NON-NLS-1$ //$NON-NLS-2$
		}
		// enter data item into list of items / PID
		currVec.add(newItem);
		// and update list in into the pid map for corresponding service
		currSvc.put(newItem.pid, currVec);
		// update map of services
		put(service, currSvc);
		// debug message of new enty
		log.finer("+" + service + "/" + String.format("0x%02X", newItem.pid) + " - " + currVec); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
	}

	/**
	 * Update all EcuDataItems with new data from buffer
	 *
	 * @param service service of current data
	 * @param pid     pid of current data
	 * @param buffer  data buffer to do conversions on
	 * @return Next expected update interval
	 */
    // SAE J1979 extended PID availability flags. Bit positions follow each
    // documented field layout, not arbitrary offsets. Unknown layouts are not guessed.
    static int supportBit(EcuDataItem item)
    {
        int p = item.pid, o = item.ofs;
        if (p == 0x65) return (Integer)item.pv.get(EcuDataPv.FID_BIT_OFS);
        if (p == 0x66 || p == 0x6E || p == 0x73 || p == 0x74 ||
            (p >= 0x78 && p <= 0x7C) || p == 0x83) return o > 0 ? (o - 1) / 2 : -1;
        if (p == 0x6D) {
            switch(o) { case 1:return 0; case 3:return 1; case 5:return 2;
                case 6:return 3; case 8:return 4; case 10:return 5; default:return -1; }
        }
        if (p == 0x70 || p == 0x71) {
            int status = (Integer)item.pv.get(EcuDataPv.FID_BIT_OFS);
            if (p == 0x70) {
                switch(o) { case 1:return 0; case 3:return 1; case 5:return 3;
                    case 7:return 4; case 9:return status == 0 ? 2 : 5; default:return -1; }
            }
            switch(o) { case 1:return 0; case 2:return 1; case 3:return 3;
                case 4:return 4; case 5:return status == 0 ? 2 : 5; default:return -1; }
        }
        if (p == 0x75 || p == 0x76) {
            switch(o) { case 1:return 0; case 2:return 1; case 3:return 2; case 5:return 3; default:return -1; }
        }
        if ((p >= 0x67 && p <= 0x6C) || p == 0x6F || p == 0x72 || p == 0x77)
            return o > 0 ? o - 1 : -1;
        return -1;
    }

    public long updateDataItems(int service, int pid, char[] buffer)
    {
        long nextUpdate = 0;
        Vector<EcuDataItem> items = getPidDataItems(service, pid);
        if (items == null) return service == 1 ? 60000L : 0L;
        boolean extended = service == 1 && ((pid >= 0x65 && pid <= 0x7C) || pid == 0x83);
        int expected = 0;
        for (EcuDataItem item : items) expected = Math.max(expected, item.requiredPayloadLength());
        if (pid == 0x70 && extended) expected = 10;
        int flags = buffer.length == 0 ? -1 : buffer[0] & 0xFF;
        boolean zeroAvailability = extended && flags == 0;
        boolean shortExtended = extended && !zeroAvailability && buffer.length < expected;
        boolean measured = false;
        for (EcuDataItem item : items) {
            int bit = extended ? supportBit(item) : -1;
            if (shortExtended) {
                item.markUnavailable("short_payload");
            } else if (extended && bit >= 0 && (flags & (1 << bit)) == 0) {
                item.markUnavailable("not_supported");
            } else {
                nextUpdate = Math.max(nextUpdate, item.updatePvFomBuffer(buffer));
                if ("measured".equals(item.availability) && (!extended || bit >= 0)) measured = true;
            }
        }
        // Retain definitions and periodically re-probe; don't permanently blacklist.
        if (service == 1 && zeroAvailability) return Math.max(nextUpdate, 60000L);
        if (service == 1 && (shortExtended || !measured)) return Math.max(nextUpdate, 15000L);
        return nextUpdate;
    }
}
