package org.deadcode.wmelite;

import java.io.File;
import java.io.FilenameFilter;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.UnsupportedCharsetException;

import java.util.ArrayList;
import java.util.List;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsParams;
import com.google.android.vending.licensing.LicenseChecker;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.AssetManager;
import android.content.res.Configuration;

import android.net.Uri;

import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.Environment;
import android.os.Parcelable;
import android.os.storage.StorageManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import org.deadcode.wmelite.billing.BillingConsumptionListener;
import org.deadcode.wmelite.billing.BillingPurchaseAcknowledgeExecuteListener;
import org.deadcode.wmelite.billing.BillingPurchaseAcknowledgeListener;
import org.deadcode.wmelite.billing.BillingPurchaseProductListener;
import org.deadcode.wmelite.billing.BillingVerifyProductsListener;
import org.deadcode.wmelite.billing.WMELiteBillingImpl;

public class WMELiteFunctions {

	public static final String IAP_RESULT_PURCHASED = "purchased";

	public static final String IAP_RESULT_RESTORED = "restored";

	public static final String IAP_RESULT_PENDING = "pending";

	public static final String IAP_RESULT_FAILED = "failed";

	private static final String TRANSACTION_HEADER = "trans_";

	private static final String TRANSACTION_EMPTY = "null";

	private static final String TAG = "WmeLiteFuncs";

	private Context c;

	private Handler iabStartPurchaseHandler;
	
	private ExpansionFileManager expFilesMgr;

	private StoreLicenseChecker stLicCkeck = new StoreLicenseChecker();

	private WMELiteBillingImpl mBillingImpl = new WMELiteBillingImpl(this);

	public WMELiteFunctions() {
	}
	
	public boolean setContext(Context c, Handler mainThreadRunHandler, String mainObb, String patchObb, LicenseChecker krabatLicenseChecker, Handler iabStartPurchaseHandler) {
		this.c = c;
		this.iabStartPurchaseHandler = iabStartPurchaseHandler;

		stLicCkeck.init(krabatLicenseChecker);

		Log.i(TAG, "WMELiteFuncs: Forwarded obb files " + mainObb + ", " + patchObb);
		
		expFilesMgr = ExpansionFileManager.getInstance(mainObb, patchObb, (StorageManager) c.getSystemService(Context.STORAGE_SERVICE));
		
		// check whether we need the storage manager
		if (expFilesMgr.needsMounting() == true)
		{
			expFilesMgr.startNewMount(mainThreadRunHandler);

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
		if (expFilesMgr != null) {
			if (expFilesMgr.needsMounting() == true) {
				expFilesMgr.triggerUnmount();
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
		return expFilesMgr.getObbMountPath();
	}
	
	public String getGamePackagePatchPath() {
		return expFilesMgr.getObbMountPathPatch();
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
        int appVersionCode;
        String appVersionName;

        String appPackageName = c.getPackageName();
        PackageInfo pi;
        try {
            pi = c.getPackageManager().getPackageInfo(appPackageName, PackageManager.GET_META_DATA);
            appVersionCode = pi.versionCode;
            appVersionName = pi.versionName;
        }
        catch (PackageManager.NameNotFoundException e){
            Log.e(TAG, "Error when querying package info:", e);

            appVersionCode = -1;
            appVersionName = "";
        }

        return appVersionName + ":" + appVersionCode;
    }

    public void sendSupportEmail(String logFileDir, String saveGameDir)
	{
		Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
		intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
		intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
		intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
		intent.setType("message/rfc822");
		intent.putExtra(Intent.EXTRA_EMAIL, new String[] {"kontakt@rapaki.de"});
		intent.putExtra(Intent.EXTRA_SUBJECT, "Bug report");

		ArrayList<Uri> fileUris = new ArrayList<>();
		// intent.putExtra(Intent.EXTRA_TEXT, "Please check the attached data and then press 'send'. Add any comments here.");
		ArrayList<String> convertedList = new ArrayList<>();
		convertedList.add("Please check the attached data and then press 'send'. Add any comments here.");

		File[] logFiles = new FileNameFilter(".log").finder(logFileDir);
		File[] saveGames = new FileNameFilter(".dsv").finder(saveGameDir);
		String authorities = c.getPackageName()+ ".fileprovider";

		for (File f : logFiles)
		{
			Uri fileURI= FileProvider.getUriForFile(c, authorities, f);
			System.out.println("Create file URI: " + fileURI);
			fileUris.add(fileURI);
			// intent.putExtra(Intent.EXTRA_STREAM, fileURI);
		}

		for (File f : saveGames)
		{
			Uri fileURI= FileProvider.getUriForFile(c, authorities, f);
			System.out.println("Create file URI: " + fileURI);
			fileUris.add(fileURI);
			// intent.putExtra(Intent.EXTRA_STREAM, fileURI);
		}

		for (Uri u : fileUris) {
			convertedList.add(u.toString());
		}

		intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, fileUris);
		// intent.putStringArrayListExtra(Intent.EXTRA_STREAM, convertedList);

		List<ResolveInfo> resInfoList = c.getPackageManager().queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY);

		for (ResolveInfo resolveInfo : resInfoList) {
			String packageName = resolveInfo.activityInfo.packageName;
			for (Uri u : fileUris) {
				c.grantUriPermission(packageName, u, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
			}
		}

		Intent chooser = Intent.createChooser(intent, "Send email...")
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
				.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
				.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
				.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

		List<ResolveInfo> chooserResInfoList = c.getPackageManager().queryIntentActivities(chooser, PackageManager.MATCH_DEFAULT_ONLY);

		for (ResolveInfo chooserResolveInfo : chooserResInfoList) {
			String packageName = chooserResolveInfo.activityInfo.packageName;
			for (Uri u : fileUris) {
				c.grantUriPermission(packageName, u, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
			}
		}

		c.startActivity(chooser);
	}

	public class FileNameFilter {

		private final String suffix;

		public FileNameFilter(String suffix)
		{
			this.suffix = suffix;
		}

		public File[] finder(String dirName){
			File dir = new File(dirName);

			return dir.listFiles(new FilenameFilter() {
				public boolean accept(File dir, String filename)
				{ return filename.endsWith(suffix); }
			} );

		}

	}

    ///////////////////////////////////////////
	// Licensing stuff
	///////////////////////////////////////////
    public void licenseCheckStart()
	{
		stLicCkeck.licenseCheckStart();
	}
	
	public int licenseCheckPoll()
	{
		return stLicCkeck.licenseCheckPoll();
	}
	
	public void licenseCheckAbort()
	{
		stLicCkeck.licenseCheckAbort();
	}
	
	public int licenseCheckResultStatus()
	{
		return stLicCkeck.licenseCheckResultStatus();
	}
	
	public String licenseCheckResultDetail()
	{
		return stLicCkeck.licenseCheckResultDetail();
	}

	///////////////////////////////////////////
	// In-app purchasing stuff
	///////////////////////////////////////////

	/**
	 * Connect in-app billing service. Called from Android lifecycle ("onCreate").
	 */
	public void setupInAppBilling()
	{
		mBillingImpl.initialize(c);
	}

	/**
	 * Disconnect in-app billing service.  Called from Android lifecycle ("onDestroy").
	 */
	public void disconnectInAppBilling()
	{
		mBillingImpl.dispose();
	}

	/**
	 * Update state of purchased items while app wasn't running.
	 * Typically called by onResume()
	 * Should not interact with the WMElite engine
	 * because this one wasn't triggered by the engine itself.
	 *
	 */
	public void updatePurchases() { mBillingImpl.refresh(); }

	/*********************************************
	 * Query in-app products and fetch details of existing products.
	 * Called from engine C code.
	 *
	 * The listener instance of "BillingVerifyProductsListener" will again call back into C
	 * with each product as being either valid or invalid.
	 *
	 * @param prodIdList
	 */
    public void iapVerifyProductsList(String prodIdList)
	{
    	// split list at ";" and prepare Java List
		String[] prodIds = prodIdList.split(";");
		final ArrayList<String> skuList = new ArrayList<>();
		for (String prodId : prodIds)
		{
			if (prodId.length() > 1)
			{
				System.out.println("Query for product ID: " + prodId);
				skuList.add(prodId);
			}
		}

		BillingVerifyProductsListener listener = new BillingVerifyProductsListener(this, skuList);
		mBillingImpl.verifyProducts(skuList, listener);
	}

	/*******************************************
	 * start a purchase.
	 * Called from engine C code.
	 *
	 * The BillingPurchaseProductListener is triggered again by the SKU details query callback
	 * (same as the verify products method), to assure that the purchase process is triggered
	 * only with a valid SKU.
	 *
	 * The call chain is complex, because it needs a valid Context object to display the
	 * system dialogues. In the end, the method iapPurchaseProcess() below is being called.
	 *
	 * @param productId
	 */
	public void iapStartPurchase(String productId)
	{
		final ArrayList<String> skuList = new ArrayList<>();
		skuList.add(productId);

		BillingPurchaseProductListener listener = new BillingPurchaseProductListener(this, productId, iabStartPurchaseHandler);
		mBillingImpl.startPurchase(skuList, listener);
	}

	/**
	 * Activity calls this function to start the purchase process, with a valid Activity object.
	 *
	 * This is called from a Handler from the main thread (GUI thread), triggered by the "start purchase"
	 * method above.
	 *
	 * @param act
	 * @param details
	 */
	public void iapPurchaseProcess(Activity act, final SkuDetails details)
	{
		mBillingImpl.continuePurchase(act, details);
	}

	/**
	 * Evaluate the onPurchasesUpdated() callback
	 *
	 * @param billingResult
	 * @param purchases
	 */
	public void iapPurchaseEvaluate(BillingResult billingResult, List<Purchase> purchases)
	{
		IAPReceiveTransactionsStartCallback();

		System.out.println("onPurchasesUpdated: billing result response code=" + billingResult.getResponseCode());
		System.out.println("onPurchasesUpdated: billing result debug message=" + billingResult.getDebugMessage());

		if (purchases != null) {
			for (Purchase p : purchases) {
				System.out.println("onPurchasesUpdated: Token=" + p.getPurchaseToken());
				String state = WMELiteFunctions.IAP_RESULT_FAILED;
				switch (p.getPurchaseState()) {
					case Purchase.PurchaseState.PURCHASED:
						System.out.println("onPurchasesUpdated: Purchase state=PURCHASED");
						state = WMELiteFunctions.IAP_RESULT_PURCHASED;
						break;
					case Purchase.PurchaseState.PENDING:
						System.out.println("onPurchasesUpdated: Purchase state=PENDING");
						state = WMELiteFunctions.IAP_RESULT_PENDING;
						break;
					default:
						System.out.println("onPurchasesUpdated: Purchase state=STRANGE");
						break;
				}

				for (String oneSku : p.getSkus()) {
					IAPAddTransactionCallback("trans_" + oneSku, oneSku, state);
				}
			}
		}
		else
		{
			// callback did not include any SKU info at all
			IAPAddTransactionCallback(TRANSACTION_HEADER + TRANSACTION_EMPTY, TRANSACTION_EMPTY, WMELiteFunctions.IAP_RESULT_FAILED);
		}

		IAPReceiveTransactionsEndCallback();
	}

	/*********************************************
	 *
	 * acknowledge a purchase.
	 * Called from engine C code.
	 *
	 * This is required from Google Play to acknowledge all purchases, otherwise they will be refunded.
	 *
	 * This method + handler will only fetch & check the purchase, and eventually start the real acknowledge.
	 */
	public void iapPurchaseAcknowledge(String transactionId) {

		String sku = transactionId.replaceFirst(TRANSACTION_HEADER, "");

		// skip the "null" transaction (see purchaseEvaluate)
		if (sku.equals(TRANSACTION_EMPTY) == false) {
			BillingPurchaseAcknowledgeListener listener = new BillingPurchaseAcknowledgeListener(this, sku);
			mBillingImpl.startAcknowledge(listener);
		}
	}

	/**
	 * Actually acknowledge a (fully purchased but not acknowledged yet) purchase.
	 *
	 * @param p
	 */
	public void iapPurchaseAcknowledgeExecute(Purchase p) {
		BillingPurchaseAcknowledgeExecuteListener listener = new BillingPurchaseAcknowledgeExecuteListener();
		mBillingImpl.executeAcknowledge(p, listener);
	}

	/********************************************
	 * used to either restore existing purchases, or to update status after a purchase
	 * Called from engine C code (isRestore currently ignored)
	 *
	 * @param isRestore
 	 */
	public void iapRefreshPreviousPurchases(final boolean isRestore)
	{
		int restoreError = 0;

		// START callback removes previous transaction list
		IAPReceiveTransactionsStartCallback();

		boolean delayedEndCallback = false;
		BillingConsumptionListener consumptionListener = new BillingConsumptionListener(this, isRestore);

		// FIXME need to check connection before calling this???
		Purchase.PurchasesResult result = mBillingImpl.updatePurchases();
		System.out.println("iapRefreshPreviousPurchases: response code=" + result.getResponseCode());

		if (result.getResponseCode() != BillingClient.BillingResponseCode.OK)
		{
			restoreError = 1;
		}

		if (result.getBillingResult() != null) {
			System.out.println("iapRefreshPreviousPurchases: billing result response code=" + result.getBillingResult().getResponseCode());
			System.out.println("iapRefreshPreviousPurchases: billing result debug message=" + result.getBillingResult().getDebugMessage());
			if (result.getBillingResult().getResponseCode() != BillingClient.BillingResponseCode.OK)
			{
				restoreError = 1;
			}
		}
		else
		{
			System.out.println("iapRefreshPreviousPurchases: null billing result");
		}
		List<Purchase> purchases = result.getPurchasesList();
		if (purchases != null) {
			for (Purchase p : purchases) {
				System.out.println("iapRefreshPreviousPurchases: SKU=" + p.getSku());
				String state = WMELiteFunctions.IAP_RESULT_FAILED;
				switch (p.getPurchaseState()) {
					case Purchase.PurchaseState.PURCHASED:
						System.out.println("iapRefreshPreviousPurchases: Purchase state=PURCHASED");
						state = WMELiteFunctions.IAP_RESULT_RESTORED;
						break;
					case Purchase.PurchaseState.PENDING:
						System.out.println("iapRefreshPreviousPurchases: Purchase state=PENDING");
						break;
					default:
						System.out.println("iapRefreshPreviousPurchases: Purchase state=STRANGE");
						break;
				}

				System.out.println("iapRefreshPreviousPurchases: isAcknowledged=" + p.isAcknowledged());

				if (p.isAcknowledged()) {
					IAPAddTransactionCallback("trans_" + p.getSku(), p.getSku(), state);
				} else {
					delayedEndCallback = true;
					mBillingImpl.runAsyncPurchaseAcknowledge(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getSku()).build(),
							consumptionListener.addPurchase(p.getSku()));
				}

				System.out.println("===============================");
			}
		}
		else
		{
			System.out.println("iapRefreshPreviousPurchases: null SKU list");
		}


		if (delayedEndCallback == false) {
			// END callback generates "TransactionsUpdated" event in engine
			IAPReceiveTransactionsEndCallback();

			// generate restore successful/failed callback
			if (isRestore == true) {
				IAPRestoreFinishedCallback(restoreError);
			}
		}
	}

	/*******************************************************************************************
	 *
	 *******************************************************************************************/

	/**
	 * These functions are used to verify whether certain products exist for the game.
	 * If they exist, their properties (name, localized price) will be sent to the engine.
	 * These methods do not check or update the product purchase status.
	 *
	 */

	/**
	 * Upon this callback the wmelite engine simply clears the list of products.
	 */
	public native void IAPReceiveProductsStartCallback();

	/**
	 * Valid product found and details provided back to engine.
	 *
	 * @param id
	 * @param name
	 * @param desc
	 * @param price
	 */
	public native void IAPAddValidProductCallback(String id, String name, String desc, String price);

	/**
	 * Product with this ID not found.
	 *
	 * @param id
	 */
	public native void IAPAddInvalidProductCallback(String id);

	/**
	 * No more products for this game. The engine itself will now trigger the game scripts to
	 * check the lists of valid / invalid products and act accordingly.
	 *
	 */
	public native void IAPReceiveProductsEndCallback();

	/*******************************************************************************************
	 *
	 *******************************************************************************************/

	/**
	 * These functions handle passing of product state information back to the wmelite engine.
	 * The state of the purchasing process is transmitted for each product. The engine must
	 * process every transaction, to assure purchases are acknowledged.
	 *
	 */

	/**
	 * This callback simply clears all previous transactions.
	 */
	public native void IAPReceiveTransactionsStartCallback();

	/**
	 * If a product status is acquired or changed during restore or purchase, this callback
	 * informs about the current state.
	 *
	 * @param transId
	 * @param productId
	 * @param state
	 */
	public native void IAPAddTransactionCallback(String transId, String productId, String state);

	/**
	 * Callback to the wmelite engine that no more transactions are being sent from the last trigger.
	 * The engine itself will now trigger the game scripts to process and acknowledge all transactions.
	 * Ideally, the game scripts will iterate through the list of transactions and process all of them,
	 * such that the list is empty again.
	 *
	 */
	public native void IAPReceiveTransactionsEndCallback();

	/*******************************************************************************************
	 *
	 *******************************************************************************************/

	/**
	 * Callback to wmelite engine after it has triggered collection of already purchased
	 * items via "iapRefreshPreviousPurchases". The information gathered during restoration
	 * is sent to the wmelite engine in form of "transactions", so this callback only
	 * informs about the restoration being finished.
	 *
	 * @param error
	 */
	public native void IAPRestoreFinishedCallback(int error);

}
