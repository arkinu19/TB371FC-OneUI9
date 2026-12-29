package com.idm.fotaagent.enabler.ui.userinit;

/**
 * Public vocabulary for a private read. No text, paths, device names or addresses from
 * a record are part of the result. "detail" uses the existing signed detail vocabulary.
 * Keep the enum identical in the client and the installer, never transmit ordinals.
 */
enum V8Event {
    DOCK_SS("usb","k_dock_ss"), DOCK_HS("usb","k_dock_hs"), HOST_GEN1("usb","k_gen1"), USB_DP_RESPONSE("usb","k_dp_response"),
    DP_COMBO("usb","k_dp_combo"), DP_TOUCH("usb","k_dp_touch"), PD_SUBMITTED("pd","k_dp_submit"), PD_REPLY("pd","k_dp_reply"), PD_SOFT_ACCEPT("pd","k_dp_soft"),
    PD_INTERRUPTED("pd","k_dp_retry"), PD_HELD("pd","k_dp_hold"), PD_NO_RETRY("pd","k_dp_stop"),
    PD_DISCARDED("pd","k_dp_discard"), USB_RESET("usb","k_reset"),
    USB_LINK("usb","k_usb","system","usb driver error"),
    USB_ENUM("usb","k_usb","system","usb connect failed"),
    USB_PHY("usb","k_phy","system","usb driver timeout"),
    PD_FAILED("pd","k_dp","charge","usbpd error"),
    DISPLAY_LINK("usb","k_dp","gpu","display connect failed"),
    SCSI_ERROR("usb","k_storage","system","usb driver failed"),
    IO_ERROR("usb","k_storage","system","usb error"),
    NTFS_READY("usb","k_ntfs_ready"), NTFS_ORIGINAL("usb","k_ntfs_skip"),
    NTFS_MOUNT("usb","k_ntfs","system","system driver load failed"),
    FUSE_READY("fs","k_fuse_ready"), FUSE_ERROR("fs","k_fuse","system","system driver error"),
    DMA_READY("mem","k_dma_ready"), DMA_ERROR("mem","k_dma","system","system driver unavailable"),
    APEX_READY("boot","k_apex_ready"), APEX_ERROR("boot","k_apex","system","system boot error"),
    BINDER_ERROR("boot","k_binder","system","kernel driver failed"),
    QDISC_ERROR("net","k_qdisc","system","kernel driver fault"),
    SEQ_NOTICE("boot","k_seq"), PEN_SYNC("pen","k_pen_sync"), PEN_EARLY("pen","k_pen_early"),
    PEN_SYNC_ERROR("pen","k_pen","pen","pen update failed"), DT2W_ARMED("touch","k_dt2w"),
    PANEL_144("panel","k_panel_144"), PANEL_COUNT("panel","k_panel_count"),
    PANEL_ERROR("panel","k_panel","gpu","display driver failed"),
    RESUME_INTERLOCK("panel","k_resume"), ADM_STAGE("audio","k_adm"), AFE_STAGE("audio","k_afe"),
    AUDIO_ERROR("audio","k_audio","system","system firmware failed"),
    NTFS_VOLUME_RO("fs","k_vol_ro"), NTFS_VOLUME_RW("fs","k_vol_rw"),
    NTFS_VOLUME_DIRTY("fs","k_vol_dirty","system","system driver corrupt"),
    NTFS_VOLUME_UNSAFE("fs","k_vol_unsafe","system","system driver rejected"),
    NTFS_VOLUME_ERROR("fs","k_vol_err","system","system driver read error"),
    EARLY_ERROR("rom","rom_early","system","system boot unavailable"),
    APEX_MISMATCH("rom","rom_apex","system","system boot mismatch"),
    APEX_PRECHECK("rom","rom_precheck","system","system boot verify failed"),
    POLICY_ERROR("rom","rom_policy","system","system load error"),
    VOLUME_RW("rom","rom_ntfs_rw"), VOLUME_RO("rom","rom_ntfs_ro"),
    VOLUME_DIRTY("rom","rom_ntfs_dirty","system","system driver corrupt"),
    VOLUME_UNSAFE("rom","rom_ntfs_unsafe","system","system driver rejected"),
    VOLUME_ERROR("rom","rom_ntfs_error","system","system driver read error"),
    BPF_ERROR("boot","k_bpf","system","kernel load failed"),
    WIFI_ERROR("wifi","k_wifi","wifi","wlan driver error"),
    GPU_ERROR("gpu","k_gpu","gpu","gpu driver error"),
    PEN_ERROR("pen","k_input","pen","pen driver error"),
    TOUCH_ERROR("touch","k_input","touch","touch driver error"),
    KEYBOARD_ERROR("touch","k_input","touch","input driver error"),
    VPP_ERROR("rom","rom_vpp","gpu","render driver error"),
    ION_ERROR("rom","rom_ion","gpu","gpu driver unavailable"),
    ART_ERROR("rom","rom_art","system","system boot failed"),
    NET_ERROR("rom","rom_net","system","system driver failed"),
    BPF_LOAD_ERROR("rom","rom_bpf","system","system load failed");

    final String domain,metric,category,detail;
    V8Event(String domain){this(domain,null);}
    V8Event(String domain,String metric){this(domain,metric,null,null);}
    V8Event(String domain,String metric,String category,String detail){
        this.domain=domain;this.metric=metric;this.category=category;this.detail=detail;
    }
    boolean fault(){return detail!=null;}
    boolean allowed(String profile){
        if(domain.equals("rom"))return false;
        switch(profile){
            case "session":case "full_r91": return true;
            case "usb_mtp": return domain.equals("usb")||domain.equals("pd")||domain.equals("fs");
            case "wqdb_battery": return domain.equals("pd");
            case "zram_mem": return domain.equals("mem");
            default:return false;
        }
    }
    String safeDetail(String source,String requested){
        if(!fault()||(!"all".equals(requested)&&!category.equals(requested)))return null;
        return source+" "+detail;
    }
}
