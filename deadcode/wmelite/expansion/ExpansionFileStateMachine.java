package org.deadcode.wmelite.expansion;

import android.os.Handler;
import android.os.storage.OnObbStateChangeListener;
import android.os.storage.StorageManager;
import android.util.Log;

public class ExpansionFileStateMachine {

	private static final String TAG = "ExpansionFileStateMachine";
	
	protected final ExpansionFileState noneMounted;
	
	protected final ExpansionFileState mainMounted;
	
	protected final ExpansionFileState patchMounted;
	
	private final Handler mainThreadRunHandler;
	
	protected ExpansionFileState soll;
	
	protected ExpansionFileState ist;
	
	public ExpansionFileStateMachine(StorageManager stMgr, String mainObbFile, String patchObbFile, Handler mainThreadRunHandler)
	{
		ExpansionFileStateChangeListener listener = new ExpansionFileStateChangeListener();
		
		noneMounted = new ExpansionFileStateNoneMounted(this, stMgr, mainObbFile, listener);
		mainMounted = new ExpansionFileStateMainMounted(this, stMgr, mainObbFile, patchObbFile, listener);
		if ((patchObbFile != null) && (patchObbFile.length() > 0))
		{
			Log.i(TAG, "Found valid OBB patch file name.");
			
			patchMounted = new ExpansionFileStatePatchMounted(this, stMgr, patchObbFile, listener);
		}
		else
		{
			Log.i(TAG, "No OBB patch file supplied.");
			
			patchMounted = null;
		}
			
		soll = noneMounted;
		ist  = noneMounted;
		
		this.mainThreadRunHandler = mainThreadRunHandler;
	}
	
	private synchronized boolean process()
	{
		boolean retVal = true;
		
		if (soll != ist)
		{
			if (soll == noneMounted)
			{
				retVal = ist.unmountRequest();
			}
			else
			{
				retVal = ist.mountRequest();
			}
		}
		else
		{
			if (soll != noneMounted)
			{
				mainThreadRunHandler.sendEmptyMessage(1);
			}
		}
		
		return retVal;
	}
	
	public boolean mountRequest()
	{
		if (patchMounted != null)
		{
			soll = patchMounted;
		}
		else
		{
			soll = mainMounted;
		}
		
		return process();
	}
	
	public boolean unmountRequest()
	{
		soll = noneMounted;
		
		return process();
	}

	/**
     * Listen to events of any mount/unmount.
     */
    public class ExpansionFileStateChangeListener extends OnObbStateChangeListener
    {
        public void onObbStateChange(String path, int state)
        {
        	ist.obbStateCallback(path, state);
        	process();
        }
    }
}
