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

package com.fr3ts0n.ecu.prot.obd;

import com.fr3ts0n.prot.TelegramListener;
import com.fr3ts0n.prot.TelegramWriter;

import java.beans.PropertyChangeEvent;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;


/**
 * Communication protocol to talk to a ELM327 OBD interface
 *
 * @author erwin
 */
public class ElmProt
	extends ObdProt
	implements TelegramListener, TelegramWriter, Runnable
{
	/**
	 * virtual OBD service for CAN monitoring
	 */
	public static final int OBD_SVC_CAN_MONITOR = 256;
	
	/**
	 * property name for ECU addresses
	 */
	public static final String PROP_ECU_ADDRESS = "ecuaddr";
	/**
	 * property name for protocol status
	 */
	public static final String PROP_STATUS = "status";
	
	/**
	 * CAN protocol handler
	 */
	public static final CanProtFord canProt = new CanProtFord();
	/**
	 * Adaptive timing handler
	 */
	public final AdaptiveTiming mAdaptiveTiming = new AdaptiveTiming();
	
	/**
	 * number of bytes expected from opponent
	 */
	private int charsExpected = 0;
	/**
	 * remember last command which was sent
	 */
	private char[] lastCommand;
    private static final String LAB_DTC_MARKER="LOTOTI_LAB_DTC:";
    private String labDtcMarker="";
    private long labDtcGeneration,labDtcUntil;
    private boolean labDtcLastSent;
    public synchronized boolean requestLabFaultCodesOnce(int svc,long generation){
        if(runDemo||service!=OBD_SVC_DATA||status!=STAT.CONNECTED||generation!=pollGeneration()
            ||identity.busy()||peugeot.busy()||audi.busy()||audiFault.busy()||enhancedRestoreBlocked
            ||!labDtcMarker.isEmpty()||labDtcLastSent)return false;
        if(svc!=OBD_SVC_READ_CODES&&svc!=OBD_SVC_PENDINGCODES&&svc!=OBD_SVC_PERMACODES)return false;
        labDtcMarker=LAB_DTC_MARKER+svc+":"+java.util.UUID.randomUUID();
        labDtcGeneration=generation;labDtcUntil=System.nanoTime()/1000000L+2000L;
        cmdQueue.add(labDtcMarker);return true;
    }
    public synchronized void cancelLabFaultCodes(){
        if(!labDtcMarker.isEmpty())cmdQueue.remove(labDtcMarker);
        labDtcMarker="";
        // A request already transmitted cannot be retracted; retry remains suppressed.
    }
    private synchronized boolean sendQueuedLabDtc(String marker){
        if(!marker.equals(labDtcMarker))return false;
        labDtcMarker="";
        if(runDemo||service!=OBD_SVC_DATA||status!=STAT.CONNECTED||pollGeneration()!=labDtcGeneration
            ||System.nanoTime()/1000000L>labDtcUntil||identity.busy()||peugeot.busy()||audi.busy()||audiFault.busy()||enhancedRestoreBlocked)return false;
        int svc=Integer.parseInt(marker.substring(LAB_DTC_MARKER.length()).split(":",2)[0]);
        tCodes.clear();sendTelegram(createTelegram(emptyBuffer,svc,0));labDtcLastSent=true;return true;
    }

	
	/**
	 * preferred ELM protocol to be selected
	 */
	static private PROT preferredProtocol = PROT.ELM_PROT_AUTO;
	
	/**
	 * list of identified ECU addresses
	 */
	private final TreeSet<Integer> ecuAddresses = new TreeSet<Integer>();
	/**
	 * selected ECU address
	 */
	private int selectedEcuAddress = 0;
	/**
	 * custom ELM initialisation commands
	 */
	private final Vector<String> customInitCommands = new Vector<String>();
	/**
	 * last detected message counter ID
	 */
	private int lastMsgId = 0;

	/**
	 * ELM protocol ID's
	 */
	public enum PROT
	{
		ELM_PROT_AUTO("Automatic"),
		ELM_PROT_J1850PWM("SAE J1850 PWM (41.6 KBaud)"),
		ELM_PROT_J1850VPW("SAE J1850 VPW (10.4 KBaud)"),
		ELM_PROT_9141_2("ISO 9141-2 (5 Baud Init)"),
		ELM_PROT_14230_4("ISO 14230-4 KWP (5 Baud Init)"),
		ELM_PROT_14230_4F("ISO 14230-4 KWP (fast Init)"),
		ELM_PROT_15765_11_F("ISO 15765-4 CAN (11 Bit ID, 500 KBit)"),
		ELM_PROT_15765_29_F("ISO 15765-4 CAN (29 Bit ID, 500 KBit)"),
		ELM_PROT_15765_11_S("ISO 15765-4 CAN (11 Bit ID, 250 KBit)"),
		ELM_PROT_15765_29_S("ISO 15765-4 CAN (29 Bit ID, 250 KBit)"),
		ELM_PROT_J1939_29_S("SAE J1939 CAN (29 bit ID, 250* kbaud)"),
		ELM_PROT_USER1_CAN_11_S("User1 CAN (11* bit ID, 125* kbaud)"),
		ELM_PROT_USER2_CAN_11_S("User2 CAN (11* bit ID, 50* kbaud)");
		private final String description;
		
		PROT(String _description)
		{
			description = _description;
		}
		
		@Override
		public String toString()
		{
			return description;
		}
	}
	
	/**
	 * possible ELM responses and ID's
	 */
	enum RSP_ID
	{
		PROMPT(">"),
		OK("OK"),
		MODEL("ELM"),
		NODATA("NODATA"),
		SEARCH("SEARCHING"),
		ERROR("ERROR"),
		NOCONN("UNABLE"),
		NOCONN2("NABLETO"),
		CANERROR("CANERROR"),
		BUSBUSY("BUSBUSY"),
		BUSERROR("BUSERROR"),
		BUSINIERR("BUSINIT:ERR"),
		BUSINIERR2("BUSINIT:BUS"),
		BUSINIERR3("BUSINIT:...ERR"),
		FBERROR("FBERROR"),
		DATAERROR("DATAERROR"),
		BUFFERFULL("BUFFERFULL"),
		STOPPED("STOPPED"),
		RXERROR("<"),
		QMARK("?"),
		UNKNOWN("");
		private final String response;
		
		RSP_ID(String response)
		{
			this.response = response;
		}
		
		@Override
		public String toString()
		{
			return response;
		}
	}
	
	/**
	 * possible communication states
	 */
	public enum STAT
	{
		UNDEFINED("Undefined"),
		INITIALIZING("Initializing"),
		INITIALIZED("Initialized"),
		ECU_DETECT("ECU detect"),
		ECU_DETECTED("ECU detected"),
		CONNECTING("Connecting"),
		CONNECTED("Connected"),
		NODATA("No data"),
		STOPPED("Stopped"),
		DISCONNECTED("Disconnected"),
		BUSERROR("BUS error"),
		DATAERROR("DATA error"),
		RXERROR("RX error"),
		ERROR("Error");
		private final String elmState;
		
		STAT(String state)
		{
			elmState = state;
		}
		
		@Override
		public String toString()
		{
			return elmState;
		}
	}
	
	/**
	 * numeric IDs for commands
	 */
	public enum CMD
	{
		RESET("Z", 0, true), ///< reset adapter
		WARMSTART("WS", 0, true), ///< warm start
		PROTOCLOSE("PC", 0, true), ///< protocol close
		DEFAULTS("D", 0, true), ///< set all to defaults
		INFO("I", 0, true), ///< request adapter info
		LOWPOWER("LP", 0, true), ///< switch to low power mode
		ECHO("E", 1, true), ///< enable/disable echo
		SETLINEFEED("L", 1, true), ///< enable/disable line feeds
		SETSPACES("S", 1, true), ///< enable/disable spaces
		SETHEADER("H", 1, true), ///< enable/disable header response
		GETPROT("DP", 0, true), ///< get protocol
		SETPROT("SP", 1, true), ///< set protocol
		CANMONITOR("MA", 0, true), ///< monitor CAN messages
		SETPROTAUTO("SPA", 1, true), ///< set protocol auto
		ADAPTTIMING("AT", 1, true), ///< Set ELM internal adaptive timing (0-2)
		SETTIMEOUT("ST", 2, true), ///< set timeout (x*4ms)
		SETTXHDR("SH", 3, true), ///< set TX header
		SETCANRXFLT("CRA", 3, true), ///< set CAN RX filter
		CLRCANRXFLT("CRA", 0, true); ///< clear CAN RX filter
		
		static final String CMD_HEADER = "AT";
		private final String command;
		final int paramDigits;
		private final boolean disablingAllowed;
		private boolean enabled = true;
		
		CMD(String cmd, int numDigitsParameter, @SuppressWarnings("SameParameterValue") boolean allowAdaption)
		{
			command = cmd;
			paramDigits = numDigitsParameter;
			disablingAllowed = allowAdaption;
		}
		
		@Override
		public String toString()
		{
			return CMD_HEADER + command;
		}
		
		public boolean isEnabled()
		{
			return enabled;
		}
		
		void setEnabled(boolean enabled)
		{
			if (disablingAllowed)
			{
				this.enabled = enabled;
			}
			// log current state
			log.fine(String.format("ELM command '%s' -> %s",
				toString(),
				this.enabled ? "enabled" : "disabled"));
		}
		
		public boolean isDisablingAllowed()
		{
			return disablingAllowed;
		}
	}
	
	/**
	 * Adaptive timing mode
	 */
	public enum AdaptTimingMode
	{
		OFF,
		ELM_AT1,
		ELM_AT2,
		SOFTWARE
	}
	
	/**
	 * Adaptive ELM timing handler
	 * * optimizes ELM message timeout at runtime
	 */
	public class AdaptiveTiming
	{
		/**
		 * for ELM message timeout handling
		 */
		/**
		 * max. ELM Message Timeout [ms]
		 */
		private static final int ELM_TIMEOUT_MAX = 1000;
		/**
		 * default ELM message timeout
		 */
		private static final int ELM_TIMEOUT_DEFAULT = 200;
		/**
		 * Learning resolution of ELM Message Timeout [ms]
		 */
		private static final int ELM_TIMEOUT_RES = 4;
		/**
		 * minimum ELM timeout
		 */
		int ELM_TIMEOUT_MIN = 12;
		/**
		 * minimum ELM timeout (learned from vehicle)
		 */
		int ELM_TIMEOUT_LRN_LOW = 12;
		/**
		 * ELM message timeout: defaults to approx 200 [ms]
		 */
		int elmMsgTimeout = ELM_TIMEOUT_MAX;
		
		/**
		 * adaptive timing handling enabled?
		 */
		private AdaptTimingMode mode = AdaptTimingMode.OFF;
		
		public AdaptTimingMode getMode()
		{
			return mode;
		}
		
		public void setMode(AdaptTimingMode mode)
		{
			
			log.info(String.format("AdaptiveTiming mode: %s -> %s",
				this.mode.toString(),
				mode.toString()));
			this.mode = mode;
			// initialize with new mode
			initialize();
		}
		
		/**
		 * min. (configured) ELM Message Timeout
		 *
		 * @return minimum (configured) ELM timeout value [ms]
		 */
		public int getElmTimeoutMin()
		{
			return ELM_TIMEOUT_MIN;
		}
		
		/**
		 * Set min. (configured) ELM Message Timeout
		 *
		 * @param elmTimeoutMin minimum (configured) ELM timeout value [ms]
		 */
		public void setElmTimeoutMin(int elmTimeoutMin)
		{
			log.info(String.format("ELM min timeout: %d -> %d",
				ELM_TIMEOUT_MIN, elmTimeoutMin));
			ELM_TIMEOUT_MIN = elmTimeoutMin;
		}
		
		/**
		 * Initialize timing hadler
		 */
		void initialize()
		{
			if (mode == AdaptTimingMode.SOFTWARE)
			{
				// ... reset learned minimum timeout ...
				setElmTimeoutLrnLow(getElmTimeoutMin());
				// set default timeout
				setElmMsgTimeout(ELM_TIMEOUT_DEFAULT);
				// switch OFF ELM internal adaptive timing
				pushCommand(CMD.ADAPTTIMING, 0);
			}
			else
			{
				pushCommand(CMD.ADAPTTIMING, mode.ordinal());
			}
		}
		
		/**
		 * Adapt ELM message timeout
		 *
		 * @param increaseTimeout increase/decrease timeout
		 */
		void adapt(boolean increaseTimeout)
		{
			if (mode != AdaptTimingMode.SOFTWARE) { return; }
			if (increaseTimeout)
			{
				// increase OBD timeout since we may expect answers too fast
				if ((elmMsgTimeout + ELM_TIMEOUT_RES) < ELM_TIMEOUT_MAX)
				{
					// increase timeout, since we have just timed out
					setElmMsgTimeout(elmMsgTimeout + ELM_TIMEOUT_RES);
					// ... and limit MIN timeout for this session
					setElmTimeoutLrnLow(elmMsgTimeout);
				}
			}
			else
			{
				// reduce OBD timeout towards minimum limit
				if ((elmMsgTimeout - ELM_TIMEOUT_RES) >= getElmTimeoutLrnLow())
				{
					setElmMsgTimeout(elmMsgTimeout - ELM_TIMEOUT_RES);
				}
				
			}
		}
		
		/**
		 * LOW Learn value ELM Message Timeout
		 *
		 * @return currently learned timout value [ms]
		 */
		private int getElmTimeoutLrnLow()
		{
			return ELM_TIMEOUT_LRN_LOW;
		}
		
		/**
		 * set LOW Learn value ELM Message Timeout
		 *
		 * @param elmTimeoutLrnLow new learn value [ms]
		 */
		private void setElmTimeoutLrnLow(int elmTimeoutLrnLow)
		{
			log.info(String.format("ELM learn timeout: %d -> %d",
				ELM_TIMEOUT_LRN_LOW, elmTimeoutLrnLow));
			ELM_TIMEOUT_LRN_LOW = elmTimeoutLrnLow;
		}
		
		/**
		 * Set message timeout to ELM adapter to wait for valid response from vehicle
		 * If this timeout expires before a valid response is received from the
		 * vehicle, the ELM adapter will respond with "NO DATA"
		 *
		 * @param newTimeout desired timeout in milliseconds
		 */
		private void setElmMsgTimeout(int newTimeout)
		{
			if (newTimeout > 0 && newTimeout != elmMsgTimeout)
			{
				log.info("ELM Timeout: " + elmMsgTimeout + " -> " + newTimeout);
				// set the timeout variable
				elmMsgTimeout = newTimeout;
				// queue the new timeout message
				pushCommand(CMD.SETTIMEOUT, newTimeout / 4);
			}
		}
	}
	
	/**
	 * Creates a new instance of ElmProtocol
	 */
	public ElmProt()
	{
	}
	
	/**
	 * set preferred ELM protocol to be used
	 *
	 * @param protoIndex preferred ELM protocol index
	 */
	public static void setPreferredProtocol(int protoIndex)
	{
		preferredProtocol = PROT.values()[protoIndex];
		log.info("Preferred protocol: " + preferredProtocol);
	}
	
	/**
	 * set ECU address to be received
	 *
	 * @param ecuAddress ECU address to be filtered / 0 = clear address filter
	 */
    private int pendingEcuAddress=-1;
    private int filterTarget;
    private boolean filterRejected;
    private int filterStep; // 0 idle, 1 filter ACK, 2 header ACK

    public synchronized void setEcuAddress(int ecuAddress)
    {
        if(runDemo || filterRejected || ecuAddress<0 || (ecuAddress!=0 && !ecuAddresses.contains(ecuAddress)))return;
        if(ecuAddress==selectedEcuAddress && filterStep==0 && pendingEcuAddress<0)return;
        pendingEcuAddress=ecuAddress;
    }

    private boolean beginEcuFilter(){
        if(pendingEcuAddress<0)return false;
        filterTarget=pendingEcuAddress;pendingEcuAddress=-1;
        String cmd=createCommand(filterTarget==0?CMD.CLRCANRXFLT:CMD.SETCANRXFLT,filterTarget);
        if(cmd==null || !CMD.SETHEADER.isEnabled())return false;
        filterStep=1;lastRxMsg="";sendTelegram(cmd.toCharArray());return true;
    }

    private boolean finishEcuFilter(){
        if(filterStep==0)return false;
        if(!"OK".equalsIgnoreCase(lastRxMsg)){
            // Adapter rejected the filter or header command: reset transport, never claim a filter.
            filterRejected=true;filterStep=0;pendingEcuAddress=-1;selectedEcuAddress=0;
            resetPollDemand();liveLimit.invalidate();cmdQueue.clear();
            responsePending=false;charsExpected=0;
            setStatus(STAT.INITIALIZING);sendTelegram("ATWS".toCharArray());return true;
        }
        if(filterStep==1){
            filterStep=2;lastRxMsg="";sendCommand(CMD.SETHEADER,0);return true;
        }
        filterStep=0;selectedEcuAddress=filterTarget;resetPollDemand();liveLimit.invalidate();
        // Drop queued pre-filter discovery continuations, not unrelated diagnostic requests.
        cmdQueue.removeIf(c->c.matches("(?i)01(00|20|40|60|80|A0|C0|E0)"));
        if(service==OBD_SVC_DATA){
            log.info(String.format(java.util.Locale.ROOT,"LOTOTI_ECU_FILTER_ACK 0x%X rediscover",selectedEcuAddress));
            sendTelegram("0100".toCharArray());return true;
        }
        return false;
    }

	/**
	 * disable a set of ELM commands ELM commands from preference
	 *
	 * @param disabledCmds set of ELM commands (ATxx strings) to be disabled
	 */
	public static void disableCommands(Set<String> disabledCmds)
	{
		for (CMD cmd : CMD.values())
		{
			cmd.setEnabled(disabledCmds == null
			               || !disabledCmds.contains(cmd.toString()));
		}
	}
	
	/**
	 * create ELM command string from command id and paramter
	 *
	 * @param cmdID ID of ELM command
	 * @param param parameter for ELM command (0 if not required)
	 * @return command char sequence or NULL if command disabled/invalid
	 */
	private String createCommand(CMD cmdID, int param)
	{
		String cmd = null;
		if (cmdID.isEnabled())
		{
			cmd = cmdID.toString();
			// if parameter is required and provided, add parameter to command
			if (cmdID.paramDigits > 0)
			{
				String fmtString = "%0".concat(String.valueOf(cmdID.paramDigits)).concat("X");
				cmd += String.format(fmtString, param);
			}
		}
		// return command String
		return cmd;
	}
	
	/**
	 * send command to ELM adapter
	 *
	 * @param cmdID ID of ELM command
	 * @param param parameter for ELM command (0 if not required)
	 */
	public void sendCommand(CMD cmdID, int param)
	{
		// now send command
		String cmd = createCommand(cmdID, param);
		if (cmd != null) { sendTelegram(cmd.toCharArray()); }
	}
	
	/**
	 * queue command to ELM command queue
	 *
	 * @param cmdID ID of ELM command
	 * @param param parameter for ELM command (0 if not required)
	 */
	private void pushCommand(CMD cmdID, int param)
	{
		String cmd = createCommand(cmdID, param);
		if (cmd != null) { cmdQueue.add(cmd); }
	}
	
	private final VehicleIdentitySession identity = new VehicleIdentitySession();
    public VehicleIdentitySession vehicleIdentity() { return identity; }
    private boolean identityOwnSend;
    private void sendIdentity(String command) { identityOwnSend=true; try { sendTelegram(command.toCharArray()); } finally { identityOwnSend=false; } }
    // A functional Mode 01 discovery request can receive several ECU bitmaps.
    // Combine only replies to this request, then submit one bitmap at the ELM prompt.
    private long discoveryMask;
    private boolean discoveryMaskSeen;
    static long mergeDiscoveryMask(long previous, int pid, String line) {
        String prefix=String.format(java.util.Locale.ROOT,"41%02X",pid);
        if(line==null || !line.matches("(?i)"+prefix+"[0-9a-f]{8}([0-9a-f]{2})*")) return previous;
        return previous | Long.parseLong(line.substring(4,12),16);
    }
    private final LiveResponseLimit liveLimit=new LiveResponseLimit();
    private String traceWire="", traceContext="";
    private final StringBuilder traceLines=new StringBuilder();
    private long traceStart, traceSeq, traceSession=System.currentTimeMillis();
    private int tracePositive, traceOther;
    private void finishTrace(String outcome){
        if(traceWire.isEmpty())return;
        String row=System.currentTimeMillis()+"\t"+traceSession+"\t"+traceSeq+"\t"+(System.nanoTime()-traceStart)/1000L
            +"\t"+traceContext+"\t"+DiagnosticTrace.escape(traceWire)+"\t"+outcome+"\t"+DiagnosticTrace.escape(traceLines.toString());
        DiagnosticTrace.event(row);
        traceWire="";
    }
    public synchronized void closeDiagnosticTrace(){cancelLabFaultCodes();finishTrace("disconnected");liveLimit.reset();resetPollDemand();audiFault.reset();}
    private volatile long fieldTraceTxNanos;
	private volatile String fieldTraceCommand = "";

	@Override
	public synchronized void sendTelegram(char[] buffer)
    {
        if (identity.busy() && !identityOwnSend) { cmdQueue.add(new String(buffer)); return; }
        if (peugeot.busy() && !peugeotOwnSend) { cmdQueue.add(new String(buffer)); return; }
        if (audi.busy() && !audiOwnSend) { cmdQueue.add(new String(buffer)); return; }
        if (audiFault.busy() && !audiFaultOwnSend) { cmdQueue.add(new String(buffer)); return; }
        if (!runDemo) {
            finishTrace("superseded");
            String plain=new String(buffer).replaceAll("\\s+","").toUpperCase(java.util.Locale.ROOT);
            if(!audiFaultOwnSend){
                if(plain.matches("ATAT[012]"))faultBaselineTiming=plain;
                if(plain.matches("ATST[0-9A-F]{2}"))faultBaselineTimeout=plain;
                if(plain.matches("AT(?:Z|WS|D)")){faultBaselineTiming="ATAT1";faultBaselineTimeout="ATST32";}
            }
            boolean eligible=status==STAT.CONNECTED && service==OBD_SVC_DATA && customInitCommands.isEmpty()
                && !identity.busy() && !audi.busy() && !peugeot.busy() && !audiFault.busy() && !enhancedRestoreBlocked
                && liveLimit.safeTopology(ecuAddresses,selectedEcuAddress);
            String wire=liveLimit.command(plain,eligible);
            if(!wire.equals(plain))buffer=wire.toCharArray();
            if(plain.matches("AT(?:Z|WS|D|SP.*)"))liveLimit.invalidate();
            traceWire=new String(buffer);traceStart=System.nanoTime();traceSeq++;
            traceContext=audiFault.busy()?"audi_fault":identity.busy()?"identity":audi.busy()?"audi":peugeot.busy()?"peugeot":status.name();
            traceLines.setLength(0);tracePositive=traceOther=0;
            GuidedCapture.event("TX",traceWire);
        }
		log.fine(this.toString() + " TX:'" + String.valueOf(buffer) + "'");
        labDtcLastSent=false;
		lastCommand = buffer;
		String fieldCommand = new String(buffer).replaceAll("\\s+", "");
		fieldTraceCommand = fieldCommand.matches("(?i)01[0-9a-f]{2}([0-9a-f]{1,2})?") ? fieldCommand : "";
		discoveryMask=0L; discoveryMaskSeen=false;
        fieldTraceTxNanos = System.nanoTime();
		if (!fieldTraceCommand.isEmpty()) log.info("FIELD_OBD TX " + fieldTraceCommand);
		super.sendTelegram(buffer);
	}
	
	/**
	 * return numeric ID to given response
	 *
	 * @param response clear text response from ELM adapter
	 */
	private static RSP_ID getResponseId(String response)
	{
		RSP_ID result = RSP_ID.UNKNOWN;
		for (RSP_ID id : RSP_ID.values())
		{
			if (response.startsWith(id.toString()))
			{
				result = id;
				break;
			}
		}
		// return ID
		return (result);
	}
	
	/**
	 * send ELM adapter to sleep mode
	 */
	public void goToSleep()
	{
		sendCommand(CMD.LOWPOWER, 0);
	}
	
	/**
	 * reset ELM adapter
	 */
	public synchronized void reset()
    {
        finishTrace("reset");liveLimit.reset();resetPollDemand();traceSession=System.currentTimeMillis();traceSeq=0;
        identity.reset(); peugeot.reset(); audi.reset(); audiFault.reset(); filterRejected=false;pendingEcuAddress=-1;filterStep=0;selectedEcuAddress=0;enhancedRestoreBlocked=false; deferredService = -1;
		// reset all learned protocol data
		super.reset();
		// either RESET or INFO command needs to be enabled
		if (CMD.RESET.isEnabled())
		{ sendCommand(CMD.RESET, 0); }
		else
		{ sendCommand(CMD.INFO, 0); }
	}
	
	/**
	 * request addresses of all connected ECUs
	 * (received IDs are evaluated in @ref:handleDataMessage)
	 */
	private void queryEcus()
	{
		// set status to ECU detection
		identity.reset(); audi.reset(); audiFault.reset();liveNoData.reset();
        setStatus(STAT.ECU_DETECT);
		
		// clear all identified ECU addresses
		ecuAddresses.clear();
        liveLimit.reset();
		// clear selected ECU
		selectedEcuAddress = 0;pendingEcuAddress=-1;filterStep=0;
		// remember to disable headers again
		pushCommand(CMD.SETHEADER, 0);
		// request PIDs (from all devices)
		cmdQueue.add("0100");
		// enable headers
		sendCommand(CMD.SETHEADER, 1);
	}
	
	private void initialize()
	{
		// set status to INITIALIZING
		setStatus(STAT.INITIALIZING);
		
		// push custom init commands
		cmdQueue.addAll(customInitCommands);
		
		// set to preferred protocol
		pushCommand(CMD.SETPROT, preferredProtocol.ordinal());
		
		// initialize adaptive timing handler
		mAdaptiveTiming.initialize();
		
		// speed up protocol by removing spaces and line feeds from output
		pushCommand(CMD.SETSPACES, 0);
		pushCommand(CMD.SETLINEFEED, 0);
		
		// immediate set echo off
		pushCommand(CMD.ECHO, 0);
	}
	
	/**
	 * Implementation of TelegramListener
	 */
	
	/**
	 * multiline response is pending, for responses w/o a length info
	 */
	private boolean responsePending = false;
    private final AudiReadSession audi = new AudiReadSession();
    public AudiReadSession audiProfile() { return audi; }
    private boolean audiOwnSend;
    private final AudiFaultSession audiFault = new AudiFaultSession();
    public AudiFaultSession audiFaultSession(){return audiFault;}
    private boolean audiFaultOwnSend;
    private String faultBaselineTiming="ATAT1", faultBaselineTimeout="ATST32";
    private void sendAudiFault(String cmd){audiFaultOwnSend=true;try{sendTelegram(cmd.toCharArray());}finally{audiFaultOwnSend=false;}}
    public synchronized boolean supportsAudiFaultScan(){
        return !runDemo && !enhancedRestoreBlocked && service==OBD_SVC_DATA
          && customInitCommands.isEmpty() && "identified".equals(identity.state())
          && "calibration_matched".equals(VehicleIdentitySession.matchPowertrain(identity.vin(),identity.modules()).get("profile_match_status"));
    }
    public synchronized boolean requestAudiFaultScan(){return supportsAudiFaultScan()&&audiFault.request();}
    private boolean tryAudiFault(){
        if(!audiFault.requested()||!supportsAudiFaultScan()||status!=STAT.CONNECTED||!ElmCanRestore.supportedBaseline(selectedEcuAddress)
           ||!String.valueOf(lastCommand).matches("(?i)01[0-9a-f]{2}([0-9a-f]{1,2})?")||!lastRxMsg.matches("(?i)41[0-9a-f]+"))return false;
        String cmd=audiFault.begin(System.currentTimeMillis(),selectedEcuAddress,faultBaselineTiming,faultBaselineTimeout);
        if(cmd==null)return false;sendAudiFault(cmd);return true;
    }
    /** Native selection gates remain authoritative; only previously responding rail sensors. */
    public synchronized String enhancedRailProfile(){
        // A missing unrelated Mode01 PID is not a transport disconnect.
        if(runDemo||enhancedRestoreBlocked||service!=OBD_SVC_DATA||(status!=STAT.CONNECTED&&status!=STAT.NODATA)
           ||!customInitCommands.isEmpty()||!ElmCanRestore.supportedBaseline(selectedEcuAddress)
           ||!ecuAddresses.contains(0x7E8)||"recording".equals(GuidedCapture.status()))return "";
        if("identified".equals(identity.state())&&"calibration_matched".equals(VehicleIdentitySession.matchPowertrain(identity.vin(),identity.modules()).get("profile_match_status"))
           &&audi.aiSensorKeys().size()==2)return "audi_q3_cuwa";
        if(VehicleIdentitySession.matchesPeugeotFieldCalibration(identity.vin(),identity.modules())&&peugeot.aiSensorKeys().size()==2)return "peugeot_208_edc17c10_br2";
        return "";
    }
    public synchronized String grantEnhancedRail(String profile,long duration){
        if(!profile.equals(enhancedRailProfile())||audi.busy()||peugeot.busy()||audiFault.requested()||audiFault.busy())return null;
        if(profile.equals("audi_q3_cuwa"))return audi.grantEnhanced(audi.aiSensorKeys().values(),duration);
        if(profile.equals("peugeot_208_edc17c10_br2"))return peugeot.grantEnhanced(peugeot.aiSensorKeys().values(),duration);
        return null;
    }
    public synchronized boolean enhancedRailActive(String profile,String token){
        return profile.equals(enhancedRailProfile())&&(profile.equals("audi_q3_cuwa")?audi.enhancedActive(token):peugeot.enhancedActive(token));
    }
    public synchronized void releaseEnhancedRail(String profile,String token){
        if(profile.equals("audi_q3_cuwa"))audi.releaseEnhanced(token);
        else if(profile.equals("peugeot_208_edc17c10_br2"))peugeot.releaseEnhanced(token);
    }
    @Override public synchronized void resetPollDemand(){
        super.resetPollDemand();
        if(audi!=null)audi.clearEnhanced();
        if(peugeot!=null)peugeot.clearEnhanced();
    }
    private boolean enhancedRestoreBlocked;
    private void sendAudi(String cmd) { audiOwnSend=true;try{sendTelegram(cmd.toCharArray());}finally{audiOwnSend=false;} }
    public synchronized void pauseAudiProfile(boolean paused) { audi.setPaused(paused); }
    private boolean tryAudi() {
        if(runDemo || enhancedRestoreBlocked || audi.paused() || !"identified".equals(identity.state()) || service!=OBD_SVC_DATA || status!=STAT.CONNECTED
                || !ElmCanRestore.supportedBaseline(selectedEcuAddress) || !customInitCommands.isEmpty() || !ecuAddresses.contains(0x7E8)
                || !String.valueOf(lastCommand).matches("(?i)01[0-9a-f]{2}([0-9a-f]{1,2})?") || !lastRxMsg.matches("(?i)41[0-9a-f]+"))return false;
        java.util.Map<String,String> match=VehicleIdentitySession.matchPowertrain(identity.vin(),identity.modules());
        String cmd=audi.begin(System.currentTimeMillis(),"calibration_matched".equals(match.get("profile_match_status")),
            "DQ500 DSG".equals(match.get("transmission"))&&ecuAddresses.contains(0x7E9),selectedEcuAddress);
        if(cmd==null)return false;sendAudi(cmd);return true;
    }
    private final PeugeotReadSession peugeot = new PeugeotReadSession();
    public PeugeotReadSession peugeotProfile() { return peugeot; }
    private boolean peugeotOwnSend;
    private int deferredService = -1;
    private boolean deferredClear;
    private void sendPeugeot(String cmd) {
        peugeotOwnSend = true;
        try { sendTelegram(cmd.toCharArray()); }
        finally { peugeotOwnSend = false; }
    }
    public synchronized void enablePeugeotProfile(boolean enabled) {
        if (!runDemo) {
            // UI requires explicit ECU-model confirmation. Missing VIN must not make the candidate unreachable.
            peugeot.enable(enabled && PeugeotReadSession.permitsConfirmedCandidate(identity.vin()), VehicleIdentitySession.matchesPeugeotFieldCalibration(identity.vin(),identity.modules()));
            log.info("PSA_PROFILE requested="+enabled+" state="+peugeot.state());
        }
    }
    private boolean tryPeugeot() {
        if (runDemo || enhancedRestoreBlocked || service != OBD_SVC_DATA || status != STAT.CONNECTED
                || !ElmCanRestore.supportedBaseline(selectedEcuAddress) || !customInitCommands.isEmpty()
                || !ecuAddresses.contains(0x7E8) || !String.valueOf(lastCommand).matches("(?i)01[0-9a-f]{2}([0-9a-f]{1,2})?")
                || !lastRxMsg.matches("(?i)41[0-9a-f]+")) return false;
        String cmd = peugeot.begin(System.currentTimeMillis(),selectedEcuAddress);
        if (cmd == null) return false;
        sendPeugeot(cmd); return true;
    }
	
	/**
	 * handle incoming protocol telegram
	 *
	 * @param buffer - telegram buffer
	 * @return number of listeners notified
	 */
	@Override
	public synchronized int handleTelegram(char[] buffer)
	{
		int result = 0;
		String bufferStr = new String(buffer);
        if (!runDemo) {
            GuidedCapture.event("RX",bufferStr);
            if(!traceWire.isEmpty()){
                if(traceLines.length()<4096)traceLines.append(bufferStr.substring(0,Math.min(bufferStr.length(),4096-traceLines.length()))).append('\n');
                if(status==STAT.ECU_DETECT && traceWire.equals("0100"))liveLimit.discovery(bufferStr);
                if(bufferStr.equals(">")){
                    String wire=traceWire;
                    boolean live=traceContext.equals("CONNECTED")&&LiveResponseLimit.isCandidate(wire);
                    boolean retry=live&&liveLimit.observe(wire,tracePositive,traceOther);
                    String raw=traceLines.toString().toUpperCase(java.util.Locale.ROOT);
                    boolean transportError=raw.matches("(?s).*(CANERROR|CAN ERROR|BUSERROR|BUS ERROR|UNABLE|BUFFERFULL|BUFFER FULL|DATAERROR|DATA ERROR|STOPPED|BUSBUSY|BUS BUSY|ERROR).*");
                    String outcome=transportError?"transport_error":raw.contains("NO DATA")||raw.contains("NODATA")?"no_data":raw.contains("?")?"rejected":
                        raw.matches("(?s).*(^|\n)(?:[0-9A-F]{3}[0-9A-F]{2})?(?:41|49|43|47|4A|62)[0-9A-F]*\n.*")?"positive":
                        raw.matches("(?s).*(^|\n)(?:[0-9A-F]{3}[0-9A-F]{2})?7F[0-9A-F]*\n.*")?"negative":
                        raw.contains("OK\n")?"ok":"prompt";
                    finishTrace(retry&&!transportError?"fallback":outcome);
                    if(retry){
                        lastCommand=wire.substring(0,4).toCharArray();
                        if(!transportError){responsePending=false;charsExpected=0;lastRxMsg="OK";sendTelegram(lastCommand);return 0;}
                    }
                }else if(!bufferStr.isEmpty()&&!bufferStr.equalsIgnoreCase(traceWire)){
                    if(LiveResponseLimit.positive(traceWire,bufferStr))tracePositive++;else traceOther++;
                }
            }
        }
        if (identity.busy()) {
            if (getResponseId(bufferStr) == RSP_ID.PROMPT) {
                String next=identity.prompt();
                log.info("IDENTITY_MODE09 state="+identity.state()+" next="+(next==null?"complete":next));
                if(next!=null){ if("ATWS".equals(next)){cmdQueue.clear();responsePending=false;charsExpected=0;} sendIdentity(next); return 0; }
                if (!runDemo && ("partial".equals(identity.state()) || "identified".equals(identity.state()))
                    && VehicleIdentitySession.matchesPeugeotFieldCalibration(identity.vin(),identity.modules())) {
                    peugeot.enable(true,true);
                    log.info("PSA_PROFILE auto_enabled exact field calibration");
                }
                responsePending=false; charsExpected=0; lastRxMsg="OK";
                if(deferredService>=0){int requested=deferredService;boolean clear=deferredClear;deferredService=-1;setStatus(STAT.ECU_DETECTED);if(requested!=service){setService(requested,clear);return 0;}}
            } else {identity.line(bufferStr);return 0;}
        }
		String traced = fieldTraceCommand;
		if (!traced.isEmpty())
		    log.fine("FIELD_OBD RX cmd=" + traced + " elapsed_ms="
		        + (System.nanoTime() - fieldTraceTxNanos) / 1000000L
		        + " data=" + bufferStr.replace("\r", "\\r").replace("\n", "\\n"));

		
		log.fine(this.toString() + " RX:'" + bufferStr + "'");
		
		// empty result
		if (buffer.length == 0)
		{
			return result;
		}
		
		// if ths is echo of last command
		if (lastTxMsg.compareToIgnoreCase(bufferStr) == 0)
		{
			// ignore echoed command
			return result;
		}
		
		// log message reception as answer to last TX message
		log.fine("ELM rx:'" + bufferStr + "' (" + lastTxMsg + ")");
		
        if (audiFault.busy()) {
            if (getResponseId(bufferStr)==RSP_ID.PROMPT) {
                String next=audiFault.prompt();
                if(next!=null){if("ATWS".equals(next)){enhancedRestoreBlocked=true;cmdQueue.clear();responsePending=false;charsExpected=0;}sendAudiFault(next);return 0;}
                responsePending=false;charsExpected=0;lastRxMsg="OK";
                if(deferredService>=0){int requested=deferredService;boolean clear=deferredClear;deferredService=-1;if(requested!=service){setService(requested,clear);return 0;}}
            }else{audiFault.line(bufferStr);return 0;}
        }
        if (audi.busy()) {
            if (getResponseId(bufferStr)==RSP_ID.PROMPT) {
                String next=audi.prompt(System.currentTimeMillis());
                if(next!=null){if("ATWS".equals(next)){enhancedRestoreBlocked=true;cmdQueue.clear();responsePending=false;charsExpected=0;}sendAudi(next);return 0;}
                responsePending=false;charsExpected=0;lastRxMsg="OK";
                if(deferredService>=0){int requested=deferredService;boolean clear=deferredClear;deferredService=-1;if(requested!=service){setService(requested,clear);return 0;}}
            }else{audi.line(bufferStr);return 0;}
        }
        if (peugeot.busy()) {
            if (getResponseId(bufferStr) == RSP_ID.PROMPT) {
                String next = peugeot.prompt(System.currentTimeMillis());
                if (next != null) {
                    if ("ATWS".equals(next)) { enhancedRestoreBlocked=true; responsePending=false; charsExpected=0; cmdQueue.clear(); }
                    sendPeugeot(next);
                    return 0;
                }
                responsePending=false; charsExpected=0; lastRxMsg="OK";
                if (deferredService >= 0) {
                    int requested=deferredService; boolean clear=deferredClear; deferredService=-1;
                    if(requested!=service) {setService(requested,clear);return 0;}
                }
                // fall through to the normal prompt scheduler
            } else { peugeot.line(bufferStr); return 0; }
        }

		// Only aggregate actual multi-ECU, headerless Mode 01 discovery.
        // ECU detection itself still uses the original address parser.
        if (!runDemo && status != STAT.ECU_DETECT && status != STAT.INITIALIZING
                && ecuAddresses.size() > 1
                && service == OBD_SVC_DATA && traced.matches("(?i)01(00|20|40|60|80|A0|C0|E0)")) {
            int pid=Integer.parseInt(traced.substring(2),16);
            String prefix=String.format(java.util.Locale.ROOT,"41%02X",pid);
            if(bufferStr.matches("(?i)"+prefix+"[0-9a-f]{8}([0-9a-f]{2})*")){
                discoveryMask=mergeDiscoveryMask(discoveryMask,pid,bufferStr);
                discoveryMaskSeen=true;
                return 0;
            }
            if(getResponseId(bufferStr)==RSP_ID.PROMPT && discoveryMaskSeen){
                long merged=discoveryMask;
                discoveryMaskSeen=false;
                responsePending=false;charsExpected=0;lastRxMsg="OK";
                setStatus(STAT.CONNECTED);
                handleDataMessage(String.format(java.util.Locale.ROOT,"41%02X%08X",pid,merged));
                log.info(String.format(java.util.Locale.ROOT,"PID_DISCOVERY_UNION %02X %08X",pid,merged));
            }
        }
        // handle response
		switch (getResponseId(bufferStr))
		{
			case SEARCH:
				setStatus(status != STAT.ECU_DETECT ? STAT.CONNECTING : status);
				// NO break here
			case QMARK:
			case NODATA:
			case OK:
			case ERROR:
			case NOCONN:
			case NOCONN2:
			case CANERROR:
			case BUSERROR:
			case BUSINIERR:
			case BUSINIERR2:
			case BUSINIERR3:
			case BUSBUSY:
			case FBERROR:
			case DATAERROR:
			case BUFFERFULL:
			case RXERROR:
				// remember this as last received message
				// do NOT respond immediately
				lastRxMsg = bufferStr;
				break;

			case STOPPED:
				// remember this as last received message
				lastRxMsg = bufferStr;
				// re-queue last command
				if(!labDtcLastSent)cmdQueue.add(String.valueOf(lastCommand));
				break;

			case MODEL:
				initialize();
				break;
			
			// received a PROMPT, what was the last response?
            case PROMPT:
                if(finishEcuFilter())break;
                final String completedCommand=String.valueOf(lastCommand);
                final int livePid=LiveNoDataPolicy.pid(completedCommand);
                final boolean normalLive=!runDemo && service==OBD_SVC_DATA && livePid>=0
                    && customInitCommands.isEmpty() && !enhancedRestoreBlocked
                    && status!=STAT.INITIALIZING && status!=STAT.ECU_DETECT;
                final long monoNow=System.nanoTime()/1_000_000L;
                if(normalLive&&LiveNoDataPolicy.matchingPositive(completedCommand,lastRxMsg))
                    liveNoData.positive(livePid,monoNow);
                boolean isolatedNoData=false;
                // check for last received message
				switch (getResponseId(lastRxMsg))
				{
					case NOCONN:
					case NOCONN2:
					case CANERROR:
					case BUSERROR:
					case BUSINIERR:
					case BUSINIERR2:
					case BUSINIERR3:
					case BUSBUSY:
					case FBERROR:
						setStatus(STAT.DISCONNECTED);
						// re-queue last command
						if(!labDtcLastSent)cmdQueue.add(String.valueOf(lastCommand));
						// queue setting to preferred protocol
						pushCommand(CMD.SETPROT, preferredProtocol.ordinal());
						// Initialize adaptive timing
						mAdaptiveTiming.initialize();
						// immediately close current protocol
						sendCommand(CMD.PROTOCLOSE, 0);
						break;
					
					case DATAERROR:
						setStatus(STAT.DATAERROR);
						sendCommand(CMD.WARMSTART, 0);
						break;
					
					case BUFFERFULL:
					case RXERROR:
						setStatus(STAT.RXERROR);
						sendCommand(CMD.WARMSTART, 0);
						break;
					
					case ERROR:
						setStatus(STAT.ERROR);
						sendCommand(CMD.WARMSTART, 0);
						break;

                    case NODATA:
                        if(!runDemo && service==OBD_SVC_DATA && completedCommand.matches("(?i)01(20|40|60|80|A0|C0|E0)") && !supportedLivePids().isEmpty()){
                            responsePending=false;charsExpected=0;isolatedNoData=true;
                        }else if(normalLive){
                            boolean recover=liveNoData.missing(livePid,monoNow);
                            if(!liveNoData.recent(monoNow))setStatus(STAT.NODATA);
                            responsePending=false;charsExpected=0;
                            if(recover){
                                // Sustained bus silence: retain bounded protocol recovery.
                                mAdaptiveTiming.adapt(true);
                                pushCommand(CMD.SETPROT,preferredProtocol.ordinal());
                            }
                            isolatedNoData=true;
                            // Continue through the normal queue/scheduler, never retry
                            // a missing PID by immediately changing protocol.
                        }else{
                        setStatus(STAT.NODATA);
						// re-queue next data item
						if (service != OBD_SVC_NONE)
						{
							cmdQueue.add(
								String.valueOf(
									createTelegram(emptyBuffer, service, getNextSupportedPid()))
							);
						}
						// increase OBD timeout since we may expect answers too fast
						mAdaptiveTiming.adapt(true);
						// set to preferred protocol
						pushCommand(CMD.SETPROT, preferredProtocol.ordinal());
                        }
						// NO break here since reaction is only quqeued
					
					case MODEL:
					case SEARCH:
					case STOPPED:
						// was already handled before prompt
					case QMARK:
						// last command stays ignored
					
					case OK:
					default:
						// if there is a pending data response, handle it now ...
						if (responsePending)
						{
							result = handleDataMessage(lastRxMsg);
						}
						
                        if(!runDemo && beginEcuFilter())break;
                        // Discard invalid lab markers without sending any ECU request.
                        boolean labSent=false;
                        while(!cmdQueue.isEmpty()&&cmdQueue.lastElement().startsWith(LAB_DTC_MARKER)){
                            String marker=cmdQueue.lastElement();cmdQueue.remove(marker);
                            if(sendQueuedLabDtc(marker)){labSent=true;break;}
                        }
                        if(labSent)break;
						// queued commands will be sent first
						if (cmdQueue.size() > 0)
						{
							// get last command
							String cmd = cmdQueue.lastElement();
							// and remove it from list
							cmdQueue.remove(cmd);
							// send the command
                            sendTelegram(cmd.toCharArray());
						}
						else
						{
                            if (!runDemo && status == STAT.ECU_DETECT && customInitCommands.isEmpty()) {
                                String first=identity.begin(ecuAddresses);
                                if(first!=null){sendIdentity(first);break;}
                            }
                            if (tryAudiFault() || (!audiFault.requested() && (tryAudi() || tryPeugeot()))) break;
							// all queued commands are sent -> we are done initializing
							if (status == STAT.INITIALIZING)
							{
								// set status to initialized
								setStatus(STAT.INITIALIZED);
								// initiate query of connected ECUs
								queryEcus();
								break;
							}
							
							// all queued commands are sent -> we are done detecting ECUs
							setStatus(status == STAT.ECU_DETECT ? STAT.ECU_DETECTED : status);
							
							switch (service)
							{
								case OBD_SVC_VEH_INFO:
									// if all pid's have been read once ...
									if (pidsWrapped)
									{
										// ... terminate service loop
										break;
									}
									// no break here ...
								case OBD_SVC_DATA:
								case OBD_SVC_FREEZEFRAME:
								{
									// otherwise the next PID will be requested
									writeTelegram(emptyBuffer, service, getNextSupportedPid());
									// reduce OBD timeout towards minimum limit
									if(!isolatedNoData)mAdaptiveTiming.adapt(false);
								}
								break;
								
								case OBD_SVC_NONE:
								default:
									// do nothing
							}
						}
				}
				break;
			
			// handle data response
			default:
				// if we are still initializing check for address entries
				switch (status)
				{
					case ECU_DETECT:
					{
						// start of 0100 response is end of address
						int adrEnd = bufferStr.indexOf("41");
						// if not a service response, check for possible NRC
						if(adrEnd < 0)
						{
							adrEnd = bufferStr.indexOf("7F01");
						}
						int adrStart = bufferStr.lastIndexOf(".") + 1;
						if (adrEnd > adrStart)
						{
							int adrLen = adrEnd - adrStart;
							if ((adrLen % 2) != 0)
							{
								/*
								 * odd address length
								 * -> CAN address length = 3 digits + 2 digits frame type
								 */
								adrLen = 3;
							}
							else
							{
								if (adrLen == 6)
								{
									/*
									 * 6 char (3 byte) prefix -> ISO9141 address <FF><RR><SS>
									 *     FF - Frame type
									 *     RR - receiver address
									 *     SS - sender address
									 */
									adrLen = 2;
									adrStart = adrEnd - adrLen;
								}
								else if (adrLen == 10)
								{
									/*
									 * 29 bit CAN address
									 * <CP><AABBCC><FT>
									 *     CP = CAN priority (5 relevant bits)
									 *     AABBCC = Address (24 Bit)
									 *     FT = Frame type
									 * -> CAN address length = 32 bits / 8 digits <CP><AABBCC>
									 */
									adrLen = 8;
									adrStart = 0;
								}
							}
							// extract address
							String address = bufferStr.substring(adrStart, adrStart + adrLen);
							
							log.fine(String.format("Found ECU address: 0x%s", address));
							// and add to list of addresses
							ecuAddresses.add(Integer.valueOf(address, 16));
						}
						return lastRxMsg.length();
					}
					default:
						break;
				}
				
				// we are connected ...
				setStatus(STAT.CONNECTED);
				
				// ELM clone verbose message (starting with '+')
				if(buffer[0] == '+')
				{
					// ignore message
					return (result);
				}
				
				// is this a length identifier?
				if (buffer[0] == '0' && buffer.length == 3)
				{
					// then remember the length to be expected
					charsExpected = Integer.valueOf(bufferStr, 16) * 2;
					lastRxMsg = "";
					return (result);
				}
				
				// is this a multi-line response
				int idx = bufferStr.indexOf(':');

				// .. or a ISO multi line response with format SVC PID MSGID DATA...
				if((idx < 0) && (buffer.length == 14))
				{
					final int[] dfcServices = {OBD_SVC_READ_CODES, OBD_SVC_PENDINGCODES, OBD_SVC_PERMACODES};
					int msgService = Integer.valueOf(bufferStr.substring(0, 2), 0x10) & ~0x40;
					// If response to current service and no DFC response ...
					if(msgService == getService()
					   && Arrays.binarySearch(dfcServices, msgService) < 0)
					{
						// Use header on 1st response, cut from continuation messages
						int msgId = Integer.valueOf(bufferStr.substring(4,6),0x10);
						if(msgId <= 1)
						{
							// 1st response line
							idx = 0;
							lastMsgId = msgId;
						}
						else if (msgId == (lastMsgId + 1))
						{
							// continuation line
							idx = 5;
							lastMsgId = msgId;
						}
						else
						{
							// NOT a ISO multi line message
							idx = -1;
							// cut additional (padding) byte
							bufferStr = bufferStr.substring(0,buffer.length-2);
						}
					}
				}

				if (idx >= 0)
				{
					if(idx == 0)
					{
						// initial ISO multiline message
						lastRxMsg = bufferStr;
						charsExpected = 0;
					}
					else if (buffer[0] == '0')
					{
						// first line of a multiline message
						lastRxMsg = bufferStr.substring(idx + 1);
					}
					else
					{
						// continuation lines
						// concat response without line counter
						lastRxMsg += bufferStr.substring(idx + 1);
					}

					/* no length known, set marker for pending response
					   response will be finished on reception of prompt */
					responsePending = (charsExpected == 0);
				}
				else
				{
					// otherwise use this as last received message
					lastRxMsg = bufferStr;
					charsExpected = 0;
					responsePending = false;
				}
				

				// if we haven't received complete result yet, then wait for the rest
				if (lastRxMsg.length() < charsExpected)
				{
					return (result);
				}
				
				// Trim a multiline response to expected length (cut off padding)
				if((charsExpected > 0) && (lastRxMsg.length() > charsExpected))
				{
					lastRxMsg = lastRxMsg.substring(0, charsExpected);
				}
				
				// if response is finished, handle it
				if (!responsePending)
				{
					result = handleDataMessage(lastRxMsg);
				}
		}
		return (result);
	}
	
	/**
	 * forward data message for further handling
	 *
	 * @param lastRxMsg received message to be forwarded
	 * @return number of bytes processed
	 */
	private int handleDataMessage(String lastRxMsg)
	{
		int result = 0;
		
		// otherwise process response
		switch (service)
		{
			case OBD_SVC_NONE:
				// ignore messages
				break;
			
			case OBD_SVC_CAN_MONITOR:
				result = canProt.handleTelegram(lastRxMsg.toCharArray());
				break;
			
			default:
				// Let the OBD protocol handle the telegram
				result = super.handleTelegram(lastRxMsg.toCharArray());
		}
		return result;
	}
	
	// switch to exit the demo thread
	public static boolean runDemo;
	private volatile DemoVehicleModel activeDemoModel;
	private static volatile String demoScenario = DemoVehicleModel.Scenario.HEALTHY.id;
	private static volatile boolean demoHeadersEnabled = false;

	/** Select LoToTi's stateful Demo scenario. Safe to change while Demo is running. */
	public static void setDemoScenario(String scenarioId)
	{
		demoScenario = DemoVehicleModel.Scenario.fromId(scenarioId).id;
	}

	public static String getDemoScenario()
	{
		return demoScenario;
	}

	public static String getDemoScenarioIds()
	{
		return DemoVehicleModel.scenarioIdsCsv();
	}

	/**
	 * run threaded loop to simulate incoming telegrams
	 */
	public void run()
	{
		runDemo = true;
		demoHeadersEnabled = false;
		DemoVehicleModel demo = new DemoVehicleModel(
			DemoVehicleModel.Scenario.fromId(demoScenario), System.currentTimeMillis());
		activeDemoModel = demo;

		log.info("ELM DEMO thread started (scenario=" + demo.getScenario().id + ")");
		while (runDemo)
		{
			try
			{
				handleTelegram(RSP_ID.MODEL.toString().toCharArray());
				// Keep AndrOBD's compatibility probes so Demo exercises the same parser paths.
				handleTelegram("+CONNECTING<<94:65:2D:9E:DF:B5".toCharArray());

				setStatus(STAT.ECU_DETECT);
				handleTelegram("SEARCHING...".toCharArray());
				handleTelegram("7EA074100000000".toCharArray());
				handleTelegram("486B104100BF9FA8919B".toCharArray());
				handleTelegram("...486B104100BF9FA8919B".toCharArray());
				handleTelegram("7E8064100000000".toCharArray());
				handleTelegram("7E9074100000000".toCharArray());
				handleTelegram("7EA074100000000".toCharArray());
				handleTelegram("18DAF110064100BE3EB811".toCharArray());
				handleTelegram("7E8037F0122".toCharArray());
				setStatus(STAT.ECU_DETECTED);

				int lastDemoService = -1;
				while (runDemo)
				{
					DemoVehicleModel.Scenario desired = DemoVehicleModel.Scenario.fromId(demoScenario);
					if (demo.getScenario() != desired)
					{
						long now = System.currentTimeMillis();
						demo.reset(desired, now);
						if (service == OBD_SVC_DATA || service == OBD_SVC_FREEZEFRAME)
						{
							sendDemoSupportedPids(demo, service);
							sendDemoSnapshot(demo, service, now);
						}
						log.info("ELM DEMO scenario changed to " + desired.id);
					}

					// ELM header toggles are useful for ECU-discovery / Mode 09 test paths.
					// AndrOBD ECU detection leaves a temporary support list behind.
					// Reset it to the selected Demo service whenever the service changes.
					boolean demoPidRegistryMissing = (service == OBD_SVC_DATA || service == OBD_SVC_FREEZEFRAME)
							&& PidPvs.isEmpty();
					if (service != lastDemoService || demoPidRegistryMissing)
					{
						lastDemoService = service;
						if (service == OBD_SVC_DATA || service == OBD_SVC_FREEZEFRAME)
						{
							long now = System.currentTimeMillis();
							sendDemoSupportedPids(demo, service);
							sendDemoSnapshot(demo, service, now);
						}
						else if (service == OBD_SVC_VEH_INFO)
						{
							sendDemoVehicleInfo(0);
						}
						Thread.sleep(20);
						continue;
					}

					if (lastCommand != null)
					{
						String cmd = new String(lastCommand).trim().toUpperCase();
						if ("ATH1".equals(cmd) || "ATH0".equals(cmd))
						{
							demoHeadersEnabled = "ATH1".equals(cmd);
							handleTelegram("OK".toCharArray());
							lastCommand = null;
							Thread.sleep(50);
							continue;
						}
					}

					switch (service)
					{
						case OBD_SVC_READ_CODES:
							sendDemoCodes(service, demo.storedCodes(System.currentTimeMillis()));
							Thread.sleep(350);
							break;

						case OBD_SVC_PENDINGCODES:
							sendDemoCodes(service, demo.pendingCodes(System.currentTimeMillis()));
							Thread.sleep(350);
							break;

						case OBD_SVC_PERMACODES:
							sendDemoCodes(service, demo.permanentCodes(System.currentTimeMillis()));
							Thread.sleep(350);
							break;

						case OBD_SVC_CLEAR_CODES:
                            if (demo.recordedProfile() != null) {
                                // Never "erase" documented historical fault evidence.
                                handleTelegram("7F0411".toCharArray());
                                Thread.sleep(350);
                                break;
                            }
							demo.clearCodes(System.currentTimeMillis());
							tCodes.clear();
							handleTelegram("44".toCharArray());
							Thread.sleep(350);
							break;

						case OBD_SVC_DATA:
						case OBD_SVC_FREEZEFRAME:
						{
							Integer pid = getNextSupportedPid();
							if (pid != 0)
							{
								byte[] payload = demo.payloadForPid(pid,
									service == OBD_SVC_FREEZEFRAME, System.currentTimeMillis());
								if (payload != null)
								{
									String reply = String.format(service == OBD_SVC_DATA
										? "41%02X%s" : "42%02X00%s", pid, bytesToHex(payload));
									handleTelegram(reply.toCharArray());
								}
							}
							else
							{
								sendDemoSupportedPids(demo, service);
							}
							break;
						}

						case OBD_SVC_VEH_INFO:
							sendDemoVehicleInfo(getNextSupportedPid());
							break;

						case OBD_SVC_CTRL_MODE:
							handleTelegram("4800C0000000".toCharArray());
							break;

						case OBD_SVC_NONE:
							break;

						default:
							handleTelegram(String.format("7F%02X11", service).toCharArray());
							Thread.sleep(350);
							break;
					}
					Thread.sleep(50);
				}
			}
			catch (Exception ex)
			{
				log.severe(ex.getLocalizedMessage() == null ? ex.toString() : ex.getLocalizedMessage());
			}
		}
		activeDemoModel = null;
		log.info("ELM DEMO thread finished");
	}

	private void sendDemoSnapshot(DemoVehicleModel demo, int obdService, long nowMs)
	{
		boolean frozen = obdService == OBD_SVC_FREEZEFRAME;
		for (int pid : demo.supportedPids())
		{
			byte[] payload = demo.payloadForPid(pid, frozen, nowMs);
			if (payload == null) continue;
			String reply = String.format(frozen ? "42%02X00%s" : "41%02X%s",
				pid, bytesToHex(payload));
			handleTelegram(reply.toCharArray());
		}
	}

	private void sendDemoSupportedPids(DemoVehicleModel demo, int obdService)
	{
		for (int start = 0; start <= 0xE0; start += 0x20)
		{
			long mask = demo.supportedMaskForCurrent(start);
			String reply = String.format(obdService == OBD_SVC_DATA
				? "41%02X%08X" : "42%02X00%08X", start, mask);
			handleTelegram(reply.toCharArray());
			if ((mask & 1L) == 0L) break;
		}
	}

	/**
	 * Queue a single DTC service request without changing the continuously
	 * selected OBD service. LoToTi uses this to keep Mode 01 telemetry alive
	 * while it distinguishes confirmed (03), pending (07), and permanent (0A)
	 * codes. Demo mode feeds the same decoder directly.
	 */
	public synchronized void requestFaultCodesOnce(int obdService)
	{
		if (obdService != OBD_SVC_READ_CODES
			&& obdService != OBD_SVC_PENDINGCODES
			&& obdService != OBD_SVC_PERMACODES)
		{
			throw new IllegalArgumentException("Unsupported DTC service: " + obdService);
		}

		tCodes.clear();
		if (runDemo)
		{
			DemoVehicleModel demo = activeDemoModel;
			if (demo == null) return;
			long now = System.currentTimeMillis();
			if (obdService == OBD_SVC_READ_CODES) sendDemoCodes(obdService, demo.storedCodes(now));
			else if (obdService == OBD_SVC_PENDINGCODES) sendDemoCodes(obdService, demo.pendingCodes(now));
			else sendDemoCodes(obdService, demo.permanentCodes(now));
			return;
		}

		// cmdQueue is consumed before the next normal PID request, then ElmProt
		// automatically resumes the currently selected service (normally Mode 01).
		cmdQueue.add(String.valueOf(createTelegram(emptyBuffer, obdService, 0)));
	}

	/**
	 * Request the standard Mode 09 identity fields LoToTi can safely ground on:
	 * VIN (02), calibration ID (04), and ECU name (0A). These requests are
	 * inserted into the command queue without changing the selected live-data
	 * service, so telemetry resumes immediately after the three replies.
	 */
	public synchronized void requestVehicleIdentity()
	{
		if (runDemo)
		{
			try
			{
				sendDemoVehicleInfo(0x02);
				sendDemoVehicleInfo(0x04);
				sendDemoVehicleInfo(0x0A);
			}
			catch (InterruptedException ex)
			{
				Thread.currentThread().interrupt();
			}
			return;
		}

		// Commands are popped from the end of the Vector, so append in reverse
		// order to request VIN first, then calibration ID, then ECU name.
		// Real CAN sessions perform exclusive discovery before polling; do not inject
        // headerless duplicate Mode 09 requests into the live queue.
        if (!"unsupported_transport".equals(identity.state())) return;
        cmdQueue.add(String.valueOf(createTelegram(emptyBuffer, OBD_SVC_VEH_INFO, 0x0A)));
		cmdQueue.add(String.valueOf(createTelegram(emptyBuffer, OBD_SVC_VEH_INFO, 0x04)));
		cmdQueue.add(String.valueOf(createTelegram(emptyBuffer, OBD_SVC_VEH_INFO, 0x02)));
	}

	private void sendDemoCodes(int obdService, List<String> codes)
	{
		StringBuilder reply = new StringBuilder(String.format("%02X%02X", obdService + 0x40,
			Math.min(0xFF, codes == null ? 0 : codes.size())));
		if (codes != null)
		{
			for (String code : codes) reply.append(bytesToHex(DemoVehicleModel.encodeDtc(code)));
		}
		handleTelegram(reply.toString().toCharArray());
	}

	private void sendDemoVehicleInfo(Integer pid) throws InterruptedException
	{
		if (pid == null) pid = 0;
		switch (pid)
		{
			case 0:
				// PIDs 02 (VIN), 04 (calibration ID), 06 (CVN), 0A (ECU name).
				if (demoHeadersEnabled)
				{
					handleTelegram("7E806490054400000".toCharArray());
					handleTelegram("7E906490054400000".toCharArray());
				}
				else handleTelegram("490054400000".toCharArray());
				break;

			case 0x02:
                RecordedVehicleReplay.Profile vehicleProfile = activeDemoModel == null ? null : activeDemoModel.recordedProfile();
                if (vehicleProfile != null) {
                    // Marker is explicitly synthetic, never a physical VIN.
                    String serial = String.format("%012d", (long)(vehicleProfile.marker.hashCode() & 0x7fffffff));
                    sendDemoVin("L0T0T" + serial);
                } else sendDemoVin("WVWZZZAUZHL0T0T01");
				break;

			case 0x04:
                RecordedVehicleReplay.Profile calibrationProfile = activeDemoModel == null ? null : activeDemoModel.recordedProfile();
                // Synthetic calibration marker identifies the replay profile.
                String cal = calibrationProfile == null ? "LOTOTI-DEMO-1500" : "LOTOT-EMU-" + calibrationProfile.marker;
                handleTelegram(("490401" + asciiHex(cal)).toCharArray());
				break;

			case 0x06:
				if (demoHeadersEnabled)
				{
					handleTelegram("7E80649060110A7D301".toCharArray());
					handleTelegram("7E90649060120B8E402".toCharArray());
				}
				else handleTelegram("49060110A7D301".toCharArray());
				break;

			case 0x0A:
				// PID 09/0A is a fixed 20-byte ASCII ECU name. Do not prefix it
				// with the item-count byte used by VIN/calibration PIDs.
                RecordedVehicleReplay.Profile ecuProfile = activeDemoModel == null ? null : activeDemoModel.recordedProfile();
                String ecmName = String.format("%-20s", ecuProfile == null ? "ECM-LOTOTI-DEMO" : "LOTOT-" + ecuProfile.marker);
                String tcmName = String.format("%-20s", "TCM-LOTOTI-DEMO");
				if (demoHeadersEnabled)
				{
					handleTelegram(("7E81016490A" + asciiHex(ecmName)).toCharArray());
					Thread.sleep(5);
					handleTelegram(("7E91016490A" + asciiHex(tcmName)).toCharArray());
				}
				else handleTelegram(("490A" + asciiHex(ecmName)).toCharArray());
				break;

			default:
				break;
		}
	}

	private void sendDemoVin(String vin)
	{
		String normalized = vin == null ? "WVWZZZAUZHL0T0T01" : vin;
		while (normalized.length() < 17) normalized += "0";
		if (normalized.length() > 17) normalized = normalized.substring(0, 17);
		handleTelegram("014".toCharArray());
		handleTelegram(("1:490201" + asciiHex(normalized.substring(0, 4))).toCharArray());
		handleTelegram(("2:" + asciiHex(normalized.substring(4, 10))).toCharArray());
		handleTelegram(("3:" + asciiHex(normalized.substring(10, 17))).toCharArray());
	}

	private static String bytesToHex(byte[] bytes)
	{
		StringBuilder result = new StringBuilder();
		if (bytes != null)
		{
			for (byte value : bytes) result.append(String.format("%02X", value & 0xFF));
		}
		return result.toString();
	}

	private static String asciiHex(String value)
	{
		StringBuilder result = new StringBuilder();
		if (value != null)
		{
			for (int i = 0; i < value.length(); i++) result.append(String.format("%02X", (int)value.charAt(i) & 0xFF));
		}
		return result.toString();
	}

	/**
	 * set custom initialisation commands
	 *
	 * @param commands custom initialisation commands
	 */
	public void setCustomInitCommands(String[] commands)
	{
		List<String> cmds = Arrays.asList(commands);
		// reverse list, since all commands are pushed rather than queued
		Collections.reverse(cmds);
		// clear list
		customInitCommands.clear();
		// add all entries
		customInitCommands.addAll(cmds);
	}
	
	/**
	 * Setter for property service.
	 *
	 * @param service    New value of property service.
	 * @param clearLists clear data list for this service
	 */
	@Override
	public synchronized void setService(int service, boolean clearLists)
    {
        if(service!=this.service)resetPollDemand();
        if (identity.busy()) { deferredService=service; deferredClear=clearLists; return; }
        if (audiFault.busy()) { deferredService=service; deferredClear=clearLists; return; }
        if (audi.busy()) { deferredService=service; deferredClear=clearLists; audi.disable(); return; }
        if (peugeot.busy()) { deferredService=service; deferredClear=clearLists; peugeot.enable(false); return; }
		// log the change in service
		if (service != this.service)
		{
			log.info("OBD Service: " + this.service + "->" + service);
			this.service = service;
			
			// send corresponding command(s)
			switch (service)
			{
				case OBD_SVC_CAN_MONITOR:
					sendCommand(CMD.CANMONITOR, 0);
					break;
				
				default:
					super.setService(service, clearLists);
			}
		}
	}
	
	/**
	 * set OBD service - compatibility function
	 *
	 * @param service New value of property service.
	 */
	public void setService(int service)
	{
		setService(service, true);
	}
	
	/**
	 * Holds value of property status.
	 */
	private STAT status = STAT.UNDEFINED;
	
	/**
	 * Getter for property status.
	 *
	 * @return Value of property status.
	 */
	public STAT getStatus()
	{
		return this.status;
	}
	
	/**
	 * Setter for property status.
	 *
	 * @param status New value of property status.
	 */
	private void setStatus(STAT status)
	{
		STAT oldStatus = this.status;
		this.status = status;
		if (status != oldStatus)
		{
            if(status==STAT.DISCONNECTED||status==STAT.STOPPED||status==STAT.INITIALIZING)resetPollDemand();
			log.info("Status change: " + oldStatus + "->" + status);
			// ECUs detected -> send identified ECU addresses
			if (status == STAT.ECU_DETECTED)
			{
				firePropertyChange(
					new PropertyChangeEvent(this, PROP_ECU_ADDRESS, null, ecuAddresses));
			}
			
			// now fire regular status change
			firePropertyChange(new PropertyChangeEvent(this, PROP_STATUS, oldStatus, status));
		}
	}
}
