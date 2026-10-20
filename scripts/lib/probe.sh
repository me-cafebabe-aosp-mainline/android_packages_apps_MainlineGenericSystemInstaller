#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#
# probe prints, tab separated:
#
#   LAYOUT  <partition> <default MiB> <minimum MiB>   of a whole disk
#           installation, the last partition takes the rest. A default of 0:
#           optional, not created unless given a size. android: with the
#           system images (and the kernel), before metadata and userdata.
#           efi_android: efi (as --size efi) with an android partition, which
#           has the kernel
#   SERIAL  <name>   a serial port, or a virtio console (hvc)
#   DRM     <driver> <render node: 1|0> <monitor connected: 1|0>   a
#           graphics device
#   SYSTEM  <uefi|bios> <EFI bits: 64|32|> <Secure Boot: 1|0|> <arch>
#           <device> <build date> <title> <default kernel command line>
#           <source found: 1|0> <why not>
#   DISK    <name> <bytes> <removable: 1|0> <usable: 1|0> <vendor and
#           model> <why not> <type, see si_disk_type>
#   PART    <name> <disk> <bytes> <filesystem> <label> <free MiB>
#           <usable: 1|0> <operating system> <why not> <firmware directory
#           of a Linux system: 1|0>
#   INSTALL <id> <disk|beside|package> <build date> <upgradable: 1|0>
#           <why not> <editable: 1|0> <why not> <kernel command line>
#           editable: the boot entries are found, see edit.sh; the command
#           line is theirs, without what the installer owns
#
# "usable" is for a whole disk installation (DISK) or an installation
# beside another operating system (PART).
#

# Sets MIB_<name> for what gets installed (MIB_efi: the content of the EFI
# system partition), MIB_BESIDE, the minimum size of an installation beside
# another operating system, and MIB_DISK_SMALLEST, the size of the smallest
# whole disk installation (images in an android partition, user data
# directories)
probe_sizes() {
    local p dev mib
    MIB_kernel=$(si_mib "$(wc -c <"$SRC_DIR/kernel")")
    MIB_ramdisk=$(si_mib "$(wc -c <"$SRC_DIR/ramdisk-all-combined.img")")
    MIB_firmware=$(source_firmware_mib)
    MIB_efi=$((MIB_kernel + MIB_ramdisk + MIB_firmware + 16))
    MIB_BESIDE=$((MIB_kernel + MIB_ramdisk + MIB_firmware + 64))
    MIB_DISK_SMALLEST=$((2 + LAYOUT_HARD_MIN_efi + LAYOUT_MIN_USERDATA))
    [ -f "$SI_GRUB/i386-pc-core.img" ] && MIB_DISK_SMALLEST=$((MIB_DISK_SMALLEST + LAYOUT_SIZE_bios))
    for p in $LAYOUT_SYSTEM_PARTS; do
        eval "dev=\$SRC_$p"
        mib=0
        [ -n "$dev" ] && mib=$(si_mib "$(si_fs_size "/dev/block/$dev")")
        eval "MIB_$p=\$mib"
        MIB_BESIDE=$((MIB_BESIDE + mib))
    done
    MIB_DISK_SMALLEST=$((MIB_DISK_SMALLEST + MIB_BESIDE))
}

probe_secure_boot() {
    local vars f
    vars=/sys/firmware/efi/efivars
    [ -d "$vars" ] || return
    [ -n "$(ls -A "$vars" 2>/dev/null)" ] || mount -t efivarfs -o ro none "$vars" 2>/dev/null
    f=$(ls "$vars"/SecureBoot-8be4df61-93ca-11d2-aa0d-00e098032b8c 2>/dev/null) || return
    od -A n -t u1 -j 4 -N 1 "$f" | tr -d ' '
}

probe_system() {
    local firmware bits
    if [ -d /sys/firmware/efi ]; then
        firmware=uefi
        bits=$(cat /sys/firmware/efi/fw_platform_size 2>/dev/null)
    else
        firmware=bios
        bits=
    fi
    printf 'SYSTEM\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$firmware" "$bits" \
        "$(probe_secure_boot)" "$(uname -m)" "$(si_device)" "$(getprop ro.build.date.utc)" \
        "$(si_title)" "$(si_default_cmdline)" "$1" "$SRC_MSG"
}

# probe_os <mount point>
probe_os() {
    local name
    if [ -f "$1/etc/os-release" ]; then
        name=$(sed -n 's/^PRETTY_NAME=//p' "$1/etc/os-release" | tr -d '"')
        echo "${name:-Linux}"
    elif [ -d "$1/Windows/System32" ]; then
        echo Windows
    elif [ -d "$1/EFI" ]; then
        echo "EFI system partition"
    fi
}

# probe_install_date <disk>: build date of a whole disk installation on
# it, or nothing
probe_install_date() {
    local system esp userdata android p
    system=
    esp=
    userdata=
    android=
    for p in $(si_partitions "$1"); do
        case $(si_partname "$p") in
        system) system=$p ;;
        efi | esp) esp=$p ;;
        userdata) userdata=$p ;;
        android) android=$p ;;
        esac
    done
    [ -n "$esp" ] && [ -n "$system$android" ] && [ -n "$userdata$android" ] || return 1
    if [ -n "$system" ]; then
        si_build_date "/dev/block/$system"
        return
    fi
    # System images in the android partition
    si_mount "$android" || return 1
    p=$SI_MNT
    if [ -f "$p/android/system.img" ]; then
        si_build_date "$p/android/system.img"
        si_umount "$p"
    else
        si_umount "$p"
        return 1
    fi
}

probe_serial_ports() {
    local t n
    for t in /sys/class/tty/*; do
        n=${t##*/}
        case $n in
        ttyS[0-9]*)
            # 8250 also registers ports that are not there, of type 0
            [ "$(cat "$t/type" 2>/dev/null)" != 0 ] || continue
            ;;
        # All of them are registered, the ones without a backend (virtio
        # console...) can not be opened
        hvc[0-9]*) (exec 3<"/dev/$n") 2>/dev/null || continue ;;
        tty | tty[0-9]* | ttynull) continue ;;
        tty*) [ -e "$t/device" ] || continue ;;
        *) continue ;;
        esac
        printf 'SERIAL\t%s\n' "$n"
    done
}

probe_drm_devices() {
    local c driver render connected s
    for c in /sys/class/drm/card[0-9]*; do
        # card0-HDMI-A-1 is a connector
        case ${c##*/} in *-*) continue ;; esac
        driver=$(readlink "$c/device/driver" 2>/dev/null)
        driver=${driver##*/}
        [ -n "$driver" ] || continue
        render=0
        for s in "$c"/device/drm/renderD*; do
            [ -e "$s" ] && render=1
        done
        connected=0
        for s in "$c"-*/status; do
            [ -e "$s" ] && [ "$(cat "$s" 2>/dev/null)" = connected ] && connected=1
        done
        printf 'DRM\t%s\t%s\t%s\n' "$driver" "$render" "$connected"
    done
}

probe() {
    local name device found src_disks busy d bytes usable why installed upgradable p disk fstype label free os m
    local linuxfw need editable editwhy cmdline
    name=$(si_install_name)
    device=$(si_device)
    if source_find; then
        found=1
        probe_sizes
    else
        found=0
    fi
    probe_system $found
    probe_serial_ports
    probe_drm_devices
    if [ "$found" = 1 ]; then
        for p in efi $LAYOUT_SYSTEM_PARTS; do
            eval "mib=\$MIB_$p"
            printf 'LAYOUT\t%s\t%s\t%s\n' "$p" "$(layout_size "$p" "$mib")" "$(layout_minimum "$p" "$mib")"
        done
        printf 'LAYOUT\tefi_android\t%s\t%s\n' "$(layout_size efi 16)" "$(layout_minimum efi 16)"
        printf 'LAYOUT\tandroid\t%s\t%s\n' "$(layout_size android "$MIB_BESIDE")" "$MIB_BESIDE"
        printf 'LAYOUT\tmetadata\t%s\t%s\n' "$LAYOUT_SIZE_metadata" "$LAYOUT_HARD_MIN_metadata"
        for p in $LAYOUT_OVERLAY_PARTS; do
            printf 'LAYOUT\t%s_overlay\t0\t%s\n' "$p" "$(layout_minimum "${p}_overlay" 0)"
        done
    fi

    src_disks=$(source_disks 2>/dev/null)
    busy=$(si_busy_disks)

    for d in $(si_disks); do
        bytes=$(si_size "$d")
        usable=0
        why=
        if [ "$found" = 0 ]; then
            why=$SRC_MSG
        elif echo "$src_disks" | grep -qx "$d"; then
            why="The running system is on this disk"
        elif echo "$busy" | grep -qx "$d"; then
            why="A partition of this disk is in use"
        elif [ "$(si_mib "$bytes")" -lt "$MIB_DISK_SMALLEST" ]; then
            why="At least $MIB_DISK_SMALLEST MiB are needed"
        else
            usable=1
        fi
        printf 'DISK\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$d" "$bytes" \
            "$(cat "/sys/block/$d/removable" 2>/dev/null || echo 0)" "$usable" \
            "$(si_disk_name "$d")" "$why" "$(si_disk_type "$d")"

        installed=$(probe_install_date "$d") || continue
        upgradable=0
        why=
        if echo "$src_disks" | grep -qx "$d"; then
            why="This is the running system"
        elif echo "$busy" | grep -qx "$d"; then
            why="A partition of this disk is in use"
        elif [ "$found" = 0 ]; then
            why=$SRC_MSG
        else
            upgradable=1
        fi
        editable=1
        editwhy=
        if ! cmdline=$(edit_disk_read "$d"); then
            editable=0
            cmdline=
            editwhy="No boot entries of the installer were found"
        fi
        printf 'INSTALL\t%s\tdisk\t%s\t%s\t%s\t%s\t%s\t%s\n' "$d" "$installed" "$upgradable" "$why" \
            "$editable" "$editwhy" "$cmdline"
    done

    for p in $(si_filesystems); do
        disk=$(si_disk_of "$p")
        fstype=$(si_blkid "$p" TYPE)
        label=$(si_blkid "$p" LABEL)
        free=
        os=
        linuxfw=0
        usable=0
        why=
        if si_mount "$p"; then
            m=$SI_MNT
            free=$(si_free "$m")
            os=$(probe_os "$m")
            beside_linux_firmware "$m" && linuxfw=1
            if [ -f "$m/$name/system.img" ]; then
                installed=$(si_build_date "$m/$name/system.img")
                upgradable=0
                why=
                if [ "$p" = "$SRC_DIR_DEV" ] && [ "$SRC_DIR_NAME" = "$name" ]; then
                    why="This is the running system"
                elif [ "$found" = 0 ]; then
                    why=$SRC_MSG
                else
                    upgradable=1
                fi
                editable=1
                editwhy=
                if ! cmdline=$(edit_beside_read "$p" "$m"); then
                    editable=0
                    cmdline=
                    editwhy="No boot entries of the installer were found"
                fi
                printf 'INSTALL\t%s\tbeside\t%s\t%s\t%s\t%s\t%s\t%s\n' "$p" "$installed" "$upgradable" "$why" \
                    "$editable" "$editwhy" "$cmdline"
            fi
            if [ -d "$m/usr/lib/android-system/$device" ]; then
                printf 'INSTALL\t%s\tpackage\t\t0\t%s\t0\t%s\t\n' "$p" \
                    "Installed by a package, upgrade it with the package manager" \
                    "Installed by a package, change its parameters in the GRUB configuration of the Linux system"
            fi
            si_umount "$m"
        fi
        why=
        # The least, with the firmware of the Linux system
        need=$((MIB_BESIDE + 1024))
        [ "$linuxfw" = 1 ] && need=$((need - MIB_firmware))
        case $fstype in
        ext4 | f2fs | ntfs)
            if [ "$found" = 0 ]; then
                why=$SRC_MSG
            elif [ -z "$free" ]; then
                why="The filesystem can not be mounted"
            elif [ "$free" -lt "$need" ]; then
                why="At least $need MiB of free space are needed"
            else
                usable=1
            fi
            ;;
        *) why="Only EXT4, F2FS and NTFS are supported" ;;
        esac
        printf 'PART\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$p" "$disk" "$(si_size "$p")" \
            "$fstype" "$label" "$free" "$usable" "$os" "$why" "$linuxfw"
    done
}
