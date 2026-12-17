package com.fr3ts0n.ecu.gui.androbd;
public final class LotoTApplication extends android.app.Application {
 @Override public void onCreate(){
  super.onCreate();
  if(BuildConfig.DEBUG)com.fr3ts0n.ecu.prot.obd.DiagnosticTrace.configure(new java.io.File(getFilesDir(),"diagnostic-traces"));
  if(BuildConfig.DEBUG)com.fr3ts0n.ecu.prot.obd.DiagnosticProfile.configureDirectory(new java.io.File(getFilesDir(),"diagnostic-profiles"));
  ProfileOtaLifecycle.initialize(this);
  KnowledgeOta.refresh(this);
 }
}
