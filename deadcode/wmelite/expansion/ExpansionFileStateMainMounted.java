package org.deadcode.wmelite.expansion;

import android.os.storage.OnObbStateChangeListener;
import android.os.storage.StorageManager;
import android.util.Log;

public class ExpansionFileStateMainMounted implements ExpansionFileState {
	
	private static final String TAG = "StateMainMounted";
	
	private final ExpansionFileStateMachine stateMachine;
	
	private final StorageManager stMgr;
	
	private final String mainObbFile;
	
	private final String patchObbFile;
	
	private final OnObbStateChangeListener listener;
	
	public ExpansionFileStateMainMounted(ExpansionFileStateMachine stateMachine, StorageManager stMgr, String mainObbFile, String patchObbFile, OnObbStateChangeListener listener)
	{
		this.stateMachine = stateMachine;
		this.stMgr = stMgr;
		this.mainObbFile = mainObbFile;
		this.patchObbFile = patchObbFile;
		this.listener = listener;
	}

	@Override
	public boolean mountRequest() {
		Log.i(TAG, "Trying to mount patch OBB file: " + patchObbFile);

		return stMgr.mountObb(patchObbFile, null, listener);
	}

	@Override
	public boolean unmountRequest() {
		Log.i(TAG, "Trying to unmount main OBB file: " + mainObbFile);

		return stMgr.unmountObb(mainObbFile, false, listener);
	}

	@Override
	public void obbStateCallback(String path, int state) {
		boolean handled = false;
		
		if ((state == OnObbStateChangeListener.ERROR_ALREADY_MOUNTED) || (state == OnObbStateChangeListener.MOUNTED))
		{
			Log.i(TAG, "Mount success, transitioning to StatePatchMounted, state=" + state);
			
			stateMachine.ist = stateMachine.patchMounted;

			handled = true;
		}
		if ((state == OnObbStateChangeListener.ERROR_NOT_MOUNTED) || (state == OnObbStateChangeListener.UNMOUNTED))
		{
			Log.i(TAG, "Unmount success, transitioning to StateNoneMounted, state=" + state);

			stateMachine.ist = stateMachine.noneMounted;

			handled = true;
		}
		
		if (handled == false)
		{
			Log.e(TAG, "Unexpected mount/unmount result, state=" + state);
		}
	}

}
