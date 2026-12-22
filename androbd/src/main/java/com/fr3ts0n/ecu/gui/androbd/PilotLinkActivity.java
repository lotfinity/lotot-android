package com.fr3ts0n.ecu.gui.androbd;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
/** Only present in the investor preview manifest. No arbitrary URLs or external extras forwarded. */
public final class PilotLinkActivity extends Activity {
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        Intent in=getIntent();
        String code=BetaAiCredential.investor()&&Intent.ACTION_VIEW.equals(in.getAction())?PilotInvitation.parse(in.getDataString()):null;
        setIntent(new Intent());
        if(code!=null)startActivity(new Intent(this,OtaActivity.class).putExtra("lototi_pilot_invite",code));
        finish();
    }
}
