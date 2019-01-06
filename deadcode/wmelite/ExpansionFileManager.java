package org.deadcode.wmelite;

import android.content.Context;
import android.os.Handler;
import android.os.storage.OnObbStateChangeListener;
import android.os.storage.StorageManager;
import android.util.Log;

import java.io.File;

import rapaki.kapsk.SHA1sum;

public class ExpansionFileManager {

    private static final String TAG = "ExpansionMgr";

    private StorageManager stMgr;
    private ObbMountListener mountListener;
    private ObbMountPatchListener mountPatchListener;

    private String mainObbFile;
    private String patchObbFile;

    private String obbMountPath;
    private String obbMountPathPatch;

    private Handler mainThreadRunHandler;

    /**
     * do nothing here because this class might stay instanciated over several activity lifecycles
     *
     */
    public ExpansionFileManager()
    {
        // empty
    }

    public boolean needsMounting()
    {
        return true;
    }

    public String getObbMountPath()
    {
        if (obbMountPath == null)
        {
            Log.e(TAG,"getGamePackagePath() called while main OBB not mounted!!! This is probably wrong!");

            // kept the incorrect logic
            return mainObbFile;
        }

        return obbMountPath;
    }

    public String getObbMountPathPatch()
    {
        if (obbMountPathPatch == null)
        {
            Log.e(TAG,"getGamePackagePatchPath() called while OBB not mounted!!! This is probably wrong!");

            // kept the incorrect logic
            return patchObbFile;
        }

        return obbMountPathPatch;
    }

    /**
     * Trigger a mount of the first OBB file.
     *
     * @param c
     * @param mainObbFile
     * @param patchObbFile
     * @param mainThreadRunHandler
     */
    public void startNewMount(Context c, String mainObbFile, String patchObbFile, Handler mainThreadRunHandler)
    {
        this.mainObbFile = mainObbFile;
        this.patchObbFile = patchObbFile;

        this.mainThreadRunHandler = mainThreadRunHandler;

        if (obbMountPath != null)
        {
            Log.e(TAG, "Triggering new mount but old main file not unmounted?");
        }
        if (obbMountPathPatch != null)
        {
            Log.e(TAG, "Triggering new mount but old patch file not unmounted?");
        }
        obbMountPath = null;
        obbMountPathPatch = null;

        stMgr = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
        if (mountListener == null) mountListener = new ObbMountListener();
        if (mountPatchListener == null) mountPatchListener = new ObbMountPatchListener();

        // a successful main mount will trigger the patch mount
        boolean success = stMgr.mountObb(mainObbFile, null, mountListener);
        if (success == false)
        {
            Log.e(TAG, "Initiating OBB main file mount failed, raw path=" + mainObbFile + " !");
        }
    }

    /**
     * Trigger OBB unmounting, starting with patch file.
     *
     */
    public void triggerUnmount()
    {
        boolean success;

        // patch unmount will trigger main unmount later
        if (obbMountPathPatch != null) {
            success = stMgr.unmountObb(patchObbFile, false, mountPatchListener);
            if (success == false) {
                Log.e(TAG, "Initiating patch OBB file unmount failed, raw path=" + patchObbFile + " !");
            }
        }
        else if (obbMountPath != null)
        {
            success = stMgr.unmountObb(mainObbFile, false, mountListener);
            if (success == false) {
                Log.e(TAG, "Initiating main OBB file unmount failed, raw path=" + mainObbFile + " !");
            }
        }
        else
        {
            Log.i(TAG, "Not triggering any OBB unmount, none mounted.");
        }
    }

    /**
     * Listen to events for mounting main file.
     */
    public class ObbMountListener extends OnObbStateChangeListener
    {
        public void onObbStateChange(String path, int state)
        {
            if ((state == ERROR_ALREADY_MOUNTED) || (state == MOUNTED))
            {
                // path is now accessible
                Log.i(TAG, "OBB mount succeeded!");
                obbMountPath = "obbmount://" + stMgr.getMountedObbPath(path);
                Log.i(TAG, "Internal OBB mount path: " + obbMountPath);

                // call to mount the patch file also, unless empty
                if (patchObbFile.length() > 0) {
                    String rawPath = patchObbFile;
                    boolean success = stMgr.mountObb(rawPath, null, mountPatchListener);
                    if (success == false) {
                        Log.e(TAG, "Initiating OBB patch file mount failed, raw path=" + rawPath + " !");
                    }
                }
                else {
                    // no patch file - start after successful main mount
                    mainThreadRunHandler.sendEmptyMessage(1);
                }
            }
            else if ((state == ERROR_NOT_MOUNTED) || (state == UNMOUNTED))
            {
                Log.i(TAG, "OBB main unmount succeeded!");
                obbMountPath = null;
            }
            else
            {
                Log.e(TAG, "OBB main mount error: " + state);
            }
        }
    }

    /**
     * Listen to events triggered by mounting patch file.
     */
    public class ObbMountPatchListener extends OnObbStateChangeListener
    {
        public void onObbStateChange(String path, int state)
        {
            if ((state == ERROR_ALREADY_MOUNTED) || (state == MOUNTED))
            {
                // path is now accessible
                Log.i(TAG, "OBB patch mount succeeded!");
                obbMountPathPatch = "obbmount://" + stMgr.getMountedObbPath(path);
                Log.i(TAG, "Internal OBB patch mount path: " + obbMountPathPatch);

                // DEBUG: compute all file hashes
                try {
                    if (false)
                    {
                        String mainPath = obbMountPath.substring(11);
                        System.out.println("pakcik0.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik0.dcp")));
                        System.out.println("pakcik1.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik1.dcp")));
                        System.out.println("pakcik2.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik2.dcp")));
                        System.out.println("pakcik3.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik3.dcp")));
                        System.out.println("pakcik4.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik4.dcp")));
                        System.out.println("pakcik5.dcp: 0x" + SHA1sum.calcSHA1(new File(mainPath + "/pakcik5.dcp")));
                        String patchPath = obbMountPathPatch.substring(11);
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
                Log.i(TAG, "OBB patch unmount succeeded!");

                obbMountPathPatch = null;

                // send an unmount for the main file
                String rawPath = mainObbFile;
                boolean success = stMgr.unmountObb(rawPath, false, mountListener);
                if (success == false)
                {
                    Log.e(TAG, "Initiating main OBB file unmount failed, raw path=" + rawPath + " !");
                }
            }
            else
            {
                Log.e(TAG, "OBB patch mount error: " + state);
            }
        }
    }


}
