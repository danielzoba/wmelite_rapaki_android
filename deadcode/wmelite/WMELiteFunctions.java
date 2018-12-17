package org.deadcode.wmelite;

import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.UnsupportedCharsetException;

import java.util.ArrayList;

import com.google.android.vending.licensing.LicenseChecker;
import com.google.android.vending.licensing.LicenseCheckerCallback;
import com.google.android.vending.licensing.Policy;

import com.android.vending.billing.IInAppBillingService;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;

import android.content.res.AssetManager;
import android.content.res.Configuration;

import android.net.Uri;

import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.os.Environment;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.storage.OnObbStateChangeListener;
import android.os.storage.StorageManager;

import org.json.JSONObject;
import org.json.JSONException;

import org.deadcode.wmelite.util.IabBroadcastReceiver.IabBroadcastListener;

import rapaki.kapsk.SHA1sum;
import java.io.File;

public class WMELiteFunctions implements IabBroadcastListener {

	private Context c;
	private StorageManager stMgr;
	private ObbMountListener mountListener;
	private ObbMountPatchListener mountPatchListener;
	private String obbMountPathOverride;
	private String obbMountPathPatchOverride;
	private Handler mainThreadRunHandler;
	
	private String appPackageName;
	private int    appVersionCode;
	private String appVersionName;
	
	private String mainObbFile;
	private String patchObbFile;
	
    private LicenseCheckerCallback krabatLicenseCheckerCallback;
    private LicenseChecker krabatLicenseChecker;

	private int    licenseCheckInProgress;
	private int    licenseCheckResult;
	private String licenseCheckDetail;
	
	private Handler iabStartPurchaseHandler;
	
	public IInAppBillingService mIABService;

	public ServiceConnection mIABServiceConn = new ServiceConnection() {
	   @Override
	   public void onServiceDisconnected(ComponentName name) {
		   mIABService = null;
	   }
	
	   @Override
	   public void onServiceConnected(ComponentName name,
		  IBinder service) {
		   mIABService = IInAppBillingService.Stub.asInterface(service);
	   }
	};

	public WMELiteFunctions() {
		obbMountPathOverride = null;
		obbMountPathPatchOverride = null;
		krabatLicenseCheckerCallback = new KrabatLicenseCheckerCallback();
		licenseCheckInProgress = 0;
		licenseCheckResult     = -1;
		licenseCheckDetail     = "n/a";
	}
	
	private boolean isStorageCallbackRequired()
	{
	     boolean ret = false;
	     
	     if (mainObbFile != null)
	     {
	          if (mainObbFile.length() > 1)
	          {
	               ret = true;   
	          }
	     }
	     if (patchObbFile != null)
	     {
	          if (patchObbFile.length() > 1)
	          {
	               ret = true;   
	          }
	     }
	     
	     return ret;
	}
	
	public boolean setContext(Context c, Handler mainThreadRunHandler, String mainObb, String patchObb, LicenseChecker krabatLicenseChecker, Handler iabStartPurchaseHandler) {
		this.c = c;
		this.krabatLicenseChecker = krabatLicenseChecker;
		this.iabStartPurchaseHandler = iabStartPurchaseHandler;

		mainObbFile = mainObb;
		patchObbFile = patchObb;
		
		System.out.println("WMELiteFuncs: Forwarded obb files " + mainObbFile + ", " + patchObbFile);
		
		// check whether we need the storage manager
		if (isStorageCallbackRequired() == true)
		{
			appPackageName = c.getPackageName();
			PackageInfo pi;
			try {
				pi = c.getPackageManager().getPackageInfo(appPackageName, PackageManager.GET_META_DATA);
				appVersionCode = pi.versionCode;
				appVersionName = pi.versionName;
			} catch (NameNotFoundException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
				appVersionCode = -1;
				appVersionName = "";
			}
			
			this.mainThreadRunHandler = mainThreadRunHandler;
			stMgr = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
			mountListener = new ObbMountListener();
			mountPatchListener = new ObbMountPatchListener();
			String rawPath = mainObbFile;
			boolean success = stMgr.mountObb(mainObbFile, null, mountListener);
			if (success == false)
			{
				System.err.println("Initiating OBB main file mount failed, raw path=" + rawPath + " !");
			}
			return true;
		}
		else
		{
			return false;
		}
	}
	
	public void init() {
		nativeInit(c.getAssets());
	}
	
	public void exit() {
		// check whether we need the storage manager
		if (isStorageCallbackRequired() == true)
		{
			String rawPath = patchObbFile;
			boolean success = stMgr.unmountObb(rawPath, false, mountPatchListener);
			if (success == false)
			{
				System.err.println("Initiating patch OBB file unmount failed, raw path=" + rawPath + " !");
			}
		}		
	}
	
	private native void nativeInit(AssetManager manager);
	
	public String getLogFileDirectory() {
		// this assumed the "external" storage exists and is mounted r/w
		return Environment.getExternalStorageDirectory().getAbsolutePath();
		
		// return "/mnt/sdcard/";
	}
	
	public String getPrivateFilesPath() {
		// this returns the app-private storage for user data
		return c.getFilesDir().getAbsolutePath();
	}

	public String getDeviceTypeHint() {
		if (c != null) {
			return ((c.getResources().getConfiguration().screenLayout
	            & Configuration.SCREENLAYOUT_SIZE_MASK)
	            >= Configuration.SCREENLAYOUT_SIZE_LARGE) ? "tablet" : "phone";
		} else {
			return "tablet";
		}
	}

	public String getGamePackagePath() {
		
		if (obbMountPathOverride != null) {
			return obbMountPathOverride;
		}
		
		System.out.println("getGamePackagePath() called while OBB not mounted!!! This is probably wrong!");
		
		return mainObbFile;

/*			
		return "" 
			+ Environment.getExternalStorageDirectory() 
			+ "/Android/obb/" 
			+ "org.deadcode.wmetouchdemo" 
			+ "/"; 
*/
	}
	
	public String getGamePackagePatchPath() {
		
		if (obbMountPathPatchOverride != null) {
			return obbMountPathPatchOverride;
		}
		
		System.out.println("getGamePackagePatchPath() called while OBB not mounted!!! This is probably wrong!");
		
		return patchObbFile;

/*			
		return "" 
			+ Environment.getExternalStorageDirectory() 
			+ "/Android/obb/" 
			+ "org.deadcode.wmetouchdemo" 
			+ "/"; 
*/
	}
	
	public String getGameFilePath() {
		// place the files here that regular WME does not package, i.e. fonts                        
		return "asset://raw";
	}

	public String getFontPath() {
		if (c != null) {
			// FIXME is this correct?
			return "asset://raw";
		} else {
			return ".";
		}
	}
	
	public String getLocalSettingsPath() {
		// for development and debugging, a local settings.xml
		// can be placed onto the device using a location
		// that can be accessed by both wmelite and the user
		
		return "asset://raw";
	}
	
	public byte[] getEncodedString(String inputString, String charsetName) {
		
		// change the default here if all the strings used in the project have the same encoding
		Charset charset = Charset.forName("US-ASCII");
		
		if (charsetName != null) {
			try {
				charset = Charset.forName(charsetName);
			} catch (IllegalCharsetNameException e1) {
				System.err.println("Charset name " + charsetName + " is illegal, using default!");
			} catch (UnsupportedCharsetException e2) {
				System.err.println("Charset name " + charsetName + " is not supported, using default!");
			}
		}
		
		// System.out.println("Encoding string '" + inputString + "' to charset " + charset.name());
		
		byte[] res = inputString.getBytes(charset);
		
		// System.out.println("Input len=" + inputString.length() + " to output byte array len=" + res.length);
		
		return res; 
	}
	
	public String getUTFString(byte[] inputBytes, String charsetName) {
		// change the default here if all the strings used in the project have the same encoding
		Charset charset = Charset.forName("US-ASCII");
		
		if (charsetName != null) {
			try {
				charset = Charset.forName(charsetName);
			} catch (IllegalCharsetNameException e1) {
				System.err.println("Charset name " + charsetName + " is illegal, using default!");
			} catch (UnsupportedCharsetException e2) {
				System.err.println("Charset name " + charsetName + " is not supported, using default!");
			}
		}
		
		String res = new String(inputBytes, charset);
		
		return res;
	}
	
	
	public void showURLInBrowser(String urlToShow)
	{
	  Intent myIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(urlToShow));
	  c.startActivity(myIntent);
	}

	public String getPlatformIdentifierString()
	{
	    String platformIdentifier = Build.MANUFACTURER + ":" + Build.PRODUCT + ":" + Build.MODEL + ":" + Build.VERSION.SDK_INT;
		return platformIdentifier.replaceAll("\\s","_");
	}
	
	public String getAppVersionString()
	{
	    return appVersionName + ":" + appVersionCode;
	}	

	public class ObbMountListener extends OnObbStateChangeListener
	{
		public void onObbStateChange(String path, int state)
		{
			if ((state == ERROR_ALREADY_MOUNTED) || (state == MOUNTED))
			{
				// path is now accessible
				System.out.println("OBB mount succeeded!");
				obbMountPathOverride = "obbmount://" + stMgr.getMountedObbPath(path);
				System.out.println("Internal OBB mount path: " + obbMountPathOverride);
				
				// call to mount the patch file also
				String rawPath = patchObbFile;
				boolean success = stMgr.mountObb(rawPath, null, mountPatchListener);
				if (success == false)
				{
					System.err.println("Initiating OBB patch file mount failed, raw path=" + rawPath + " !");
				}
			}
			else if ((state == ERROR_NOT_MOUNTED) || (state == UNMOUNTED))
			{
				System.out.println("OBB main unmount succeeded!");
				obbMountPathOverride = null;
			}
			else
			{
				System.err.println("OBB main mount error: " + state);
			}
		}
	}
	
	public class ObbMountPatchListener extends OnObbStateChangeListener
	{
		public void onObbStateChange(String path, int state)
		{
			if ((state == ERROR_ALREADY_MOUNTED) || (state == MOUNTED))
			{
				// path is now accessible
				System.out.println("OBB patch mount succeeded!");
				obbMountPathPatchOverride = "obbmount://" + stMgr.getMountedObbPath(path);
				System.out.println("Internal OBB patch mount path: " + stMgr.getMountedObbPath(path));
				
				// DEBUG: compute all file hashes
				try {
					if (false)
					{
						String mainPath = getGamePackagePath().substring(11);
						System.out.println("pakcik0.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik0.dcp")));
						System.out.println("pakcik1.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik1.dcp")));
						System.out.println("pakcik2.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik2.dcp")));
						System.out.println("pakcik3.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik3.dcp")));
						System.out.println("pakcik4.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik4.dcp")));
						System.out.println("pakcik5.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik5.dcp")));
						String patchPath = getGamePackagePatchPath().substring(11);
						System.out.println("touch2.dcp: 0x" + SHA1sum.calcSHA1(new File(patchPath + "/touch2.dcp")));
					}
				} catch (Exception e) {
					// no handling if this fails
					e.printStackTrace();
				}
				
				// now we can signal go to the app
				mainThreadRunHandler.sendEmptyMessage(1);
			}
			else if ((state == ERROR_NOT_MOUNTED) || (state == UNMOUNTED))
			{
				System.out.println("OBB patch unmount succeeded!");

				obbMountPathPatchOverride = null;
				
				// send an unmount for the main file
				String rawPath = mainObbFile;
				boolean success = stMgr.unmountObb(rawPath, false, mountListener);
				if (success == false)
				{
					System.err.println("Initiating main OBB file unmount failed, raw path=" + rawPath + " !");
				}
			}
			else
			{
				System.err.println("OBB patch mount error: " + state);
			}
		}
	}
	
	public void licenseCheckStart()
	{
		licenseCheckInProgress = 1;
		krabatLicenseChecker.checkAccess(krabatLicenseCheckerCallback);
	}
	
	public int licenseCheckPoll()
	{
		return licenseCheckInProgress;
	}
	
	public void licenseCheckAbort()
	{
		licenseCheckInProgress = 0;
	}
	
	public int licenseCheckResultStatus()
	{
		return licenseCheckResult;
	}
	
	public String licenseCheckResultDetail()
	{
		return licenseCheckDetail;
	}

    private class KrabatLicenseCheckerCallback implements LicenseCheckerCallback {
        public void allow(int policyReason) {
            // Should allow user access.

        	System.out.println("License check success! PolicyReason=" + policyReason);
        	
        	licenseCheckDetail = "License ok : " + policyReason;
        	
        	licenseCheckInProgress = 0;
            licenseCheckResult     = 0;
        }

        public void dontAllow(int policyReason) {
            // Should not allow access. In most cases, the app should assume
            // the user has access unless it encounters this. If it does,
            // the app should inform the user of their unlicensed ways
            // and then either shut down the app or limit the user to a
            // restricted set of features.
            // In this example, we show a dialog that takes the user to Market.
            // If the reason for the lack of license is that the service is
            // unavailable or there is another problem, we display a
            // retry button on the dialog and a different message.
        	System.out.println("License check problem! PolicyReason=" + policyReason);
            
        	licenseCheckDetail = "License problem : " + policyReason;

        	if (policyReason == Policy.RETRY)
            {
        		// there was an issue during checking, maybe try again
        		licenseCheckResult     = -1;
            }
            else
            {
            	// check successful, result is unlicensed
            	licenseCheckResult     = 1;
            }
            
            licenseCheckInProgress = 0;
        }

        public void applicationError(int errorCode) {
            // This is a polite way of saying the developer made a mistake
            // while setting up or calling the license checker library.
            // Please examine the error code and fix the error.
        	
        	System.out.println("License check error! Errorcode=" + errorCode);

        	licenseCheckDetail = "Internal error : " + errorCode;
            
            licenseCheckInProgress = 0;
            licenseCheckResult     = -1;
        }
    }
    
    public void iapVerifyProductsList(String prodIdList)
	{
    	// split at ";"
		String[] prodIds = prodIdList.split(";");
		final ArrayList<String> skuList = new ArrayList<String> ();
		for (String prodId : prodIds)
		{
			if (prodId.length() > 1)
			{
				System.out.println("Query for product ID: " + prodId);
				skuList.add(prodId);
			}
		}
		
		// asynchronous query for all products
		final Bundle querySkus = new Bundle();
		querySkus.putStringArrayList("ITEM_ID_LIST", skuList);
		new Thread() {
			public void run() {
				
				// START callback deletes all previous valid/invalid products
				IAPReceiveProductsStartCallback();

				if (mIABService != null)
				{
					try {
						Bundle skuDetails = mIABService.getSkuDetails(3,
							c.getPackageName(), "inapp", querySkus);
					
						int response = skuDetails.getInt("RESPONSE_CODE");
						if (response == 0) {
							ArrayList<String> responseList
								= skuDetails.getStringArrayList("DETAILS_LIST");
	
							for (String thisResponse : responseList) {
								JSONObject object = new JSONObject(thisResponse);
							
								if (object != null)
								{
									String sku = object.getString("productId");
									String price = object.getString("price");
									String title = object.getString("title");
									String description = object.getString("description");
								
									// add valid items to list
									IAPAddValidProductCallback(sku, title, description, price);
								
									// remove from the request list
									skuList.remove(sku);
								}
							}
						
							// all remaining items from the request are invalid (they do not exist)
							for (String invalidProductId : skuList)
							{
								IAPAddInvalidProductCallback(invalidProductId);
							}

						}
						else {
							System.out.println("Inapp query products status code=" + response);
						}
					
					} catch (RemoteException re) {
						re.printStackTrace();
					} catch (JSONException je) {
						je.printStackTrace();
					}
				}
				else {
					System.out.println("Inapp billing service is NULL");
				}

				
				// END callback generates "ProductsValidated" event in engine
				IAPReceiveProductsEndCallback();
			}
		}.start();
	}
	
	public void iapStartPurchase(String productId)
	{
		Message msg = iabStartPurchaseHandler.obtainMessage();
		msg.obj = productId;
		iabStartPurchaseHandler.sendMessage(msg);
	}
	
	@Override
    public void receivedBroadcast() {
        System.out.println("Received PURCHASES_UPDATED broadcast notification. Querying inventory.");
        iapRefreshPreviousPurchases(false);
    }

	
	// used to either restore existing purchases, or to update status after a purchase
	public void iapRefreshPreviousPurchases(final boolean isRestore)
	{
		new Thread() {
			public void run() {
				
				// START callback removes previous transaction list
				IAPReceiveTransactionsStartCallback();
				
				int restoreError = 0;

				if (mIABService != null)
				{

					try {
					
						Bundle ownedItems = mIABService.getPurchases(3, c.getPackageName(), "inapp", null);
					
						int response = ownedItems.getInt("RESPONSE_CODE");
					
						System.out.println("Inapp get purchases status code=" + response);
					
						if (response == 0) {
							ArrayList<String> ownedSkus =
								ownedItems.getStringArrayList("INAPP_PURCHASE_ITEM_LIST");
							ArrayList<String>  purchaseDataList =
								ownedItems.getStringArrayList("INAPP_PURCHASE_DATA_LIST");
							ArrayList<String>  signatureList =
								ownedItems.getStringArrayList("INAPP_DATA_SIGNATURE_LIST");
							String continuationToken =
								ownedItems.getString("INAPP_CONTINUATION_TOKEN");
	
							System.out.println("Inapp get purchases list size=" + purchaseDataList.size());
							
							for (int i = 0; i < purchaseDataList.size(); ++i) {
								// String signature = signatureList.get(i);
								String sku = ownedSkus.get(i);
								String purchaseData = purchaseDataList.get(i);
	
								JSONObject jo = new JSONObject(purchaseData);
								String jsonStatus = jo.getString("purchaseState");
								String state = "failed";
								if (jsonStatus.equals("0"))
								{
									state = "restored";
								}
								else if (jsonStatus.equals("1"))
								{
									state = "cancelled";
								}
							
								System.out.println("Inapp purchase " + i + " sku='" + sku + "' state=" + state);
							
								IAPAddTransactionCallback("trans_" + sku, sku, state);
							}
						}
					} catch (RemoteException re) {
						re.printStackTrace();
						restoreError = 1;
					} catch (JSONException je) {
						je.printStackTrace();
						restoreError = 1;
					}
				}
				
				// END callback generates "TransactionsUpdated" event in engine
				IAPReceiveTransactionsEndCallback();
				
				// generate restore successful/failed callback
				if (isRestore == true)
				{
					IAPRestoreFinishedCallback(restoreError);
				}
			}
		}.start();
	}
	
	public native void IAPAddValidProductCallback(String id, String name, String desc, String price);

	public native void IAPAddInvalidProductCallback(String id);

	public native void IAPReceiveProductsStartCallback();

	public native void IAPReceiveProductsEndCallback();

	public native void IAPAddTransactionCallback(String transId, String productId, String state);

	public native void IAPReceiveTransactionsStartCallback();

	public native void IAPReceiveTransactionsEndCallback();

	public native void IAPRestoreFinishedCallback(int error);

}
