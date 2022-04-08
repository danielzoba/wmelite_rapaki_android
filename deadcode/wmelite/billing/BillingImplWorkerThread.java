package org.deadcode.wmelite.billing;

import android.app.Activity;
import android.content.Context;

import androidx.annotation.NonNull;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesResponseListener;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsParams;
import com.android.billingclient.api.SkuDetailsResponseListener;

import java.util.ArrayList;
import java.util.LinkedList;

public class BillingImplWorkerThread extends Thread implements BillingClientStateListener {

    // the rather static listener for purchase updates
    private final PurchasesUpdatedListener purchasesUpdatedListener;

    // billing client object can be recreated, but there must be only one
    private BillingClient billingClient;

    // main thread alive marker
    private boolean threadActive;

    private final LifecycleAction lcAction;

    // the In-app tasks for the worker thread
    private final LinkedList<IAPTask> iapTasks;

    public BillingImplWorkerThread(PurchasesUpdatedListener listener) {
        purchasesUpdatedListener = listener;
        billingClient = null;
        threadActive = false;
        lcAction = new LifecycleAction();
        iapTasks = new LinkedList<>();
    }

    public void startThread(Context c) {
        billingClient = BillingClient.newBuilder(c).
                enablePendingPurchases().
                setListener(purchasesUpdatedListener).
                build();

        synchronized (iapTasks) {
            iapTasks.clear();
        }

        threadActive = true;

        start();
    }

    public void stopThread() {
        synchronized(lcAction) {
            lcAction.doShutdown();
            lcAction.notify();
        }
    }

    public void doRefresh() {
        synchronized(iapTasks) {
            iapTasks.add(new IAPTask(IAPTaskType.REFRESH));
        }
        synchronized(lcAction) {
            lcAction.addTask();
            lcAction.notify();
        }
    }

    public void doSkuDetails(ArrayList<String> skuList, SkuDetailsResponseListener listener) {
        SkuDetailsParams.Builder params = SkuDetailsParams.newBuilder();
        params.setSkusList(skuList).setType(BillingClient.SkuType.INAPP);

        IAPTask t = new IAPTask(IAPTaskType.SKUDETAILS);
        t.setSkuDetailsParams(params.build());
        t.setSkuDetailsResponseListener(listener);

        synchronized(iapTasks) {
            iapTasks.add(t);
        }
        synchronized(lcAction) {
            lcAction.addTask();
            lcAction.notify();
        }
    }

    public void doPurchase(Activity act, SkuDetails details) {
        BillingFlowParams purchaseParams =
                BillingFlowParams.newBuilder()
                        .setSkuDetails(details)
                        .build();

        IAPTask t = new IAPTask(IAPTaskType.PURCHASE);
        t.setActivity(act);
        t.setBillingFlowParams(purchaseParams);

        synchronized(iapTasks) {
            iapTasks.add(t);
        }
        synchronized(lcAction) {
            lcAction.addTask();
            lcAction.notify();
        }
    }

    public void doQueryPurchases(PurchasesResponseListener listener) {
        IAPTask t = new IAPTask(IAPTaskType.QUERYPURCHASES);
        t.setPurchasesResponseListener(listener);

        synchronized(iapTasks) {
            iapTasks.add(t);
        }
        synchronized(lcAction) {
            lcAction.addTask();
            lcAction.notify();
        }
    }

    public void doAcknowledge(Purchase p, AcknowledgePurchaseResponseListener listener) {
        AcknowledgePurchaseParams acknowledgePurchaseParams =
                AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(p.getPurchaseToken())
                        .build();

        IAPTask t = new IAPTask(IAPTaskType.ACKNOWLEDGE);
        t.setAcknowledgePurchaseParams(acknowledgePurchaseParams);
        t.setAcknowledgePurchaseResponseListener(listener);

        synchronized(iapTasks) {
            iapTasks.add(t);
        }
        synchronized(lcAction) {
            lcAction.addTask();
            lcAction.notify();
        }
    }

    @Override
    public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
        synchronized(lcAction) {
            lcAction.doConnected();
            lcAction.notify();
        }
    }

    @Override
    public void onBillingServiceDisconnected() {
        synchronized(lcAction) {
            lcAction.doDisconnected();
            lcAction.notify();
        }
    }

    @Override
    public void run() {

        billingClient.startConnection(this);

        boolean connected = false;

        while (threadActive == true) {

            boolean requestShutdown = false;

            boolean requestReconnect = false;

            // wait on lifecycle actions
            synchronized (lcAction) {

                requestShutdown = lcAction.isShutdown();

                requestReconnect = lcAction.getConnectionState() == BillingConnectionState.DISCONNECTED;

                connected = lcAction.getConnectionState() == BillingConnectionState.CONNECTED;

                // don't wait if shutdown requested
                if (requestShutdown == false) {
                    // don't wait if disconnected
                    if (requestReconnect == false) {
                        // don't wait if connected and tasks pending
                        if ((lcAction.taskPending() == false) || (lcAction.getConnectionState() != BillingConnectionState.CONNECTED)) {
                            // we can wait, either no tasks or not fully connected
                            try {
                                lcAction.wait(5000);
                            } catch (InterruptedException e) {
                                e.printStackTrace();
                            }
                        }
                    }
                }
            }

            if (requestShutdown == true) {

                // disconnect intentionally and end thread, pending tasks will be deleted
                System.out.println("===> IAP shutdown <===");
                threadActive = false;
                billingClient.endConnection();
                connected = false;

            } else if (requestReconnect == true) {

                // if it wasn't due to shutdown, try to reestablish connection
                connected = false;
                if (threadActive == true) {
                    System.out.println("===> IAP reconnect <===");
                    synchronized (lcAction) {
                        lcAction.doConnPending();
                    }
                    billingClient.startConnection(this);
                }

            } else {

                // check regularly if there are tasks to be executed
                if ((threadActive == true) && (connected == true)) {

                    IAPTask t = null;

                    // System.out.println("===> IAP process <===");

                    synchronized(iapTasks) {
                        if (iapTasks.isEmpty() == false) {
                            t = iapTasks.removeFirst();
                        }
                        if (iapTasks.isEmpty() == true) {
                            synchronized (lcAction) {
                                lcAction.clearTasks();
                            }
                        }
                    }

                    if (t != null) {
                        switch (t.getTaskType()) {
                            case SKUDETAILS:
                                System.out.println("===> IAP SKUDETAILS <===");
                                billingClient.querySkuDetailsAsync(t.getSkuDetailsParams(), t.getSkuDetailsResponseListener());
                                break;
                            case PURCHASE:
                                System.out.println("===> IAP PURCHASE <===");
                                // return code not evaluated
                                billingClient.launchBillingFlow(t.getActivity(), t.getBillingFlowParams());
                                break;
                            case QUERYPURCHASES:
                                System.out.println("===> IAP QUERYPURCHASES <===");
                                billingClient.queryPurchasesAsync(BillingClient.SkuType.INAPP, t.getPurchasesResponseListener());
                                break;
                            case ACKNOWLEDGE:
                                System.out.println("===> IAP ACKNOWLEDGE <===");
                                billingClient.acknowledgePurchase(t.getAcknowledgePurchaseParams(), t.getAcknowledgePurchaseResponseListener());
                                break;
                           case REFRESH:
                                System.out.println("===> IAP REFRESH <===");
                                // dummy
                                break;
                        }

                        synchronized (lcAction) {
                            lcAction.finishTask();
                        }
                    }
                }
            }
        }

        billingClient = null;
    }

    private class LifecycleAction {

        private boolean shutdownRequest;

        private BillingConnectionState connectionState;

        private int pendingTasks;

        public LifecycleAction() {
            shutdownRequest = false;
            connectionState = BillingConnectionState.DISCONNECTED;
            pendingTasks = 0;
        }

        public void doShutdown() {
            shutdownRequest = true;
        }

        public boolean isShutdown() {
            return shutdownRequest;
        }

        public void doDisconnected() {
            connectionState = BillingConnectionState.DISCONNECTED;
        }

        public void doConnPending() {
            connectionState = BillingConnectionState.PENDING;
        }

        public void doConnected() {
            connectionState = BillingConnectionState.CONNECTED;
        }

        public BillingConnectionState getConnectionState() {
            return connectionState;
        }

        public void addTask() {
            pendingTasks++;
        }

        public boolean taskPending() {
            return (pendingTasks > 0) ? true : false;
        }

        public void finishTask() {
            pendingTasks--;
        }

        public void clearTasks() {
            pendingTasks = 0;
        }
    }

    private enum BillingConnectionState {
        DISCONNECTED,
        PENDING,
        CONNECTED
    }

    private class IAPTask {

        private final IAPTaskType type;

        private SkuDetailsParams skuDetailsParams;

        private SkuDetailsResponseListener skuDetailsResponseListener;

        private Activity act;

        private BillingFlowParams purchaseParams;

        private PurchasesResponseListener purchasesResponseListener;

        private Purchase purchase;

        private AcknowledgePurchaseParams acknowledgePurchaseParams;

        private AcknowledgePurchaseResponseListener acknowledgePurchaseResponseListener;

        public IAPTask(IAPTaskType type) {
            this.type = type;
        }

        public void setSkuDetailsParams(SkuDetailsParams skuDetailsParams) {
            this.skuDetailsParams = skuDetailsParams;
        }

        public SkuDetailsParams getSkuDetailsParams() {
            return skuDetailsParams;
        }

        public void setSkuDetailsResponseListener(SkuDetailsResponseListener skuDetailsResponseListener) {
            this.skuDetailsResponseListener = skuDetailsResponseListener;
        }

        public SkuDetailsResponseListener getSkuDetailsResponseListener() {
            return skuDetailsResponseListener;
        }

        public IAPTaskType getTaskType() {
            return type;
        }

        public void setActivity(Activity act) {
            this.act = act;
        }

        public Activity getActivity() {
            return act;
        }

        public void setBillingFlowParams(BillingFlowParams purchaseParams) {
            this.purchaseParams = purchaseParams;
        }

        private BillingFlowParams getBillingFlowParams() {
            return purchaseParams;
        }

        public void setPurchasesResponseListener(PurchasesResponseListener purchasesResponseListener) {
            this.purchasesResponseListener = purchasesResponseListener;
        }

        public PurchasesResponseListener getPurchasesResponseListener() {
            return purchasesResponseListener;
        }

        public void setAcknowledgePurchaseParams(AcknowledgePurchaseParams acknowledgePurchaseParams) {
            this.acknowledgePurchaseParams = acknowledgePurchaseParams;
        }

        public AcknowledgePurchaseParams getAcknowledgePurchaseParams() {
            return acknowledgePurchaseParams;
        }

        public void setAcknowledgePurchaseResponseListener(AcknowledgePurchaseResponseListener acknowledgePurchaseResponseListener) {
            this.acknowledgePurchaseResponseListener = acknowledgePurchaseResponseListener;
        }

        public AcknowledgePurchaseResponseListener getAcknowledgePurchaseResponseListener() {
            return acknowledgePurchaseResponseListener;
        }
    }

    private enum IAPTaskType {
        SKUDETAILS,
        PURCHASE,
        QUERYPURCHASES,
        ACKNOWLEDGE,
        REFRESH
    }
}
