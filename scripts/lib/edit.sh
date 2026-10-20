#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#
# Edits the kernel command line of an installation: the parameters on the
# linux lines of its GRUB entries. What the installer owns on those lines
# (androidboot.android_dir, android_dir_dev and mount_*, which say where
# the installation is) stays as it is, as do the titles and the entries
# themselves. Nothing of the system is written.
#
# The entries are where the installation put them (disk.sh, beside.sh): a
# whole disk installation has EFI/BOOT/grub.cfg on its EFI system
# partition. One beside another operating system has EFI/<name>/grub.cfg
# on the EFI system partition of the disk, and the entries in the GRUB
# menu of a Linux system on the partition: the script
# /etc/grub.d/35_<name>, or a block of custom.cfg.
#
# edit_read, edit_write only use awk: they also run on the host shell.
#

EDIT_OWNED='function owned(t) { return t ~ /^androidboot\.(android_dir|android_dir_dev|mount_[a-z_]+)=/ }'

# edit_read <file> [custom.cfg block name]: the parameters of the first linux
# line, without the ones the installer owns
edit_read() {
    awk -v block="$2" "$EDIT_OWNED"'
    BEGIN { inb = (block == "") }
    block != "" && $0 == "### BEGIN " block " ###" { inb = 1; next }
    block != "" && $0 == "### END " block " ###" { inb = 0 }
    inb && $1 == "linux" {
        for (i = 3; i <= NF; i++) {
            if (!owned($i)) {
                printf "%s%s", sep, $i
                sep = " "
            }
        }
        print ""
        exit
    }' "$1"
}

# edit_write <file> <command line> [custom.cfg block name]: the file with the
# parameters of every linux line (of the block) replaced. What the installer
# owns is kept, also from the command line given: it must not move an
# installation.
edit_write() {
    NEW=$2 awk -v block="$3" "$EDIT_OWNED"'
    BEGIN {
        inb = (block == "")
        n = split(ENVIRON["NEW"], t, " ")
        new = ""
        for (i = 1; i <= n; i++) {
            if (!owned(t[i])) new = new (new == "" ? "" : " ") t[i]
        }
    }
    {
        if (block != "") {
            if ($0 == "### BEGIN " block " ###") inb = 1
            else if ($0 == "### END " block " ###") inb = 0
        }
        if (inb && $1 == "linux") {
            kept = ""
            for (i = 3; i <= NF; i++) {
                if (owned($i)) kept = kept " " $i
            }
            match($0, /^[ \t]*/)
            printf "%slinux %s%s%s\n", substr($0, 1, RLENGTH), $2, (new == "" ? "" : " " new), kept
            next
        }
        print
    }' "$1"
}

# edit_apply <file> <command line> [custom.cfg block name]: replaced as a
# whole once complete
edit_apply() {
    edit_write "$@" >"$1.new" && mv -f "$1.new" "$1" || si_die "Could not write $1"
}

# edit_mount <partition> <ro|rw>: mounts it like si_mount, or, if the running
# system has it mounted (its ESP or Android directory), shares that mount.
# A second mount with other flags fails. Sets SI_MNT and SI_FSTYPE.
edit_mount() {
    local majmin found mp opts m
    majmin=$(cat "/sys/class/block/$1/dev" 2>/dev/null)
    found=$(awk -v d="$majmin" '
        $3 == d && $4 == "/" { for (i = 7; $i != "-"; i++);
                               print $5, $6, $(i + 1); exit }' /proc/self/mountinfo)
    if [ -z "$majmin" ] || [ -z "$found" ]; then
        si_mount "$1" "$2"
        return
    fi
    set -- "$1" "$2" $found
    mp=$3
    opts=$4
    case ,$opts, in
    *,rw,*) ;;
    *) [ "$2" = rw ] && return 1 ;;
    esac
    mkdir -p "$SI_TMP"
    m=$(mktemp -d "$SI_TMP/m.XXXXXX") || return 1
    if ! mount --bind "$mp" "$m"; then
        rmdir "$m"
        return 1
    fi
    SI_MNT=$m
    SI_FSTYPE=$5
    SI_MOUNTS="$m $SI_MOUNTS"
}

# edit_esp <disk>: the EFI system partition of a whole disk installation
edit_esp() {
    local p
    for p in $(si_partitions "$1"); do
        case $(si_partname "$p") in
        efi | esp)
            echo "$p"
            return 0
            ;;
        esac
    done
    return 1
}

# edit_disk_read <disk>: the parameters of a whole disk installation, fails
# if it has no entries
edit_disk_read() {
    local esp out rc
    esp=$(edit_esp "$1") && edit_mount "$esp" ro || return 1
    rc=1
    if [ -f "$SI_MNT/EFI/BOOT/grub.cfg" ]; then
        out=$(edit_read "$SI_MNT/EFI/BOOT/grub.cfg")
        rc=0
    fi
    si_umount "$SI_MNT"
    [ "$rc" = 0 ] && echo "$out"
    return $rc
}

# edit_linux_cfgdir <root of a Linux system>: its GRUB directory with
# grub.cfg, where custom.cfg goes
edit_linux_cfgdir() {
    local d
    for d in boot/grub2 boot/grub; do
        if [ -f "$1/$d/grub.cfg" ]; then
            echo "$1/$d"
            return 0
        fi
    done
    return 1
}

# edit_beside_read <partition> <its mount point>: the parameters of an
# installation beside another operating system, fails if it has no entries
edit_beside_read() {
    local name d esp out rc
    name=$(si_install_name)
    if [ -f "$2/etc/grub.d/35_$name" ]; then
        edit_read "$2/etc/grub.d/35_$name"
        return 0
    fi
    d=$(edit_linux_cfgdir "$2") &&
        grep -q "^### BEGIN $name ###\$" "$d/custom.cfg" 2>/dev/null &&
        {
            edit_read "$d/custom.cfg" "$name"
            return 0
        }
    esp=$(beside_find_esp "$(si_disk_of "$1")") && edit_mount "$esp" ro || return 1
    rc=1
    if [ -f "$SI_MNT/EFI/$name/grub.cfg" ]; then
        out=$(edit_read "$SI_MNT/EFI/$name/grub.cfg")
        rc=0
    fi
    si_umount "$SI_MNT"
    [ "$rc" = 0 ] && echo "$out"
    return $rc
}

# edit_disk_write <disk>
edit_disk_write() {
    local esp cfg
    esp=$(edit_esp "$1") || si_die "No installation on $1"
    edit_mount "$esp" rw || si_die "Could not mount the EFI system partition"
    cfg=$SI_MNT/EFI/BOOT/grub.cfg
    [ -f "$cfg" ] || si_die "No installation on $1"
    si_stage destructive
    si_progress 50 "Writing the boot entries"
    edit_apply "$cfg" "$CMDLINE"
    sync
    si_umount "$SI_MNT"
    si_progress 100 "Done"
}

# edit_beside_write <partition>
edit_beside_write() {
    local name m esp esp_mnt esp_cfg script cfgdir custom edited
    name=$(si_install_name)
    edit_mount "$1" rw || si_die "Could not mount $1"
    m=$SI_MNT
    [ -f "$m/$name/system.img" ] || si_die "No installation on $1"
    if ! touch "$m/.systeminstaller" 2>/dev/null; then
        si_die "$1 can only be mounted read-only. If it is used by Windows, turn off Fast Startup and shut Windows down completely."
    fi
    rm -f "$m/.systeminstaller"

    # Where the entries are: all of them are changed
    esp_cfg=
    esp_mnt=
    if esp=$(beside_find_esp "$(si_disk_of "$1")") && edit_mount "$esp" rw; then
        if [ -f "$SI_MNT/EFI/$name/grub.cfg" ]; then
            esp_mnt=$SI_MNT
            esp_cfg=$SI_MNT/EFI/$name/grub.cfg
        else
            si_umount "$SI_MNT"
        fi
    fi
    script=
    custom=
    if [ -f "$m/etc/grub.d/35_$name" ]; then
        script=$m/etc/grub.d/35_$name
    elif cfgdir=$(edit_linux_cfgdir "$m") && grep -q "^### BEGIN $name ###\$" "$cfgdir/custom.cfg" 2>/dev/null; then
        custom=$cfgdir/custom.cfg
    fi
    [ -n "$esp_cfg$script$custom" ] || si_die "The installation on $1 has no boot entries"

    si_stage destructive
    edited=0
    si_progress 30 "Writing the boot entries"
    if [ -n "$esp_cfg" ]; then
        edit_apply "$esp_cfg" "$CMDLINE"
        sync
        si_umount "$esp_mnt"
        echo "Changed the entries on the EFI system partition"
        edited=1
    fi
    if [ -n "$script" ]; then
        edit_apply "$script" "$CMDLINE"
        chmod 0755 "$script"
        si_progress 60 "Updating the GRUB menu of the Linux system"
        if beside_update_grub "$1" "$m"; then
            echo "Changed the GRUB menu of the Linux system on this partition"
            edited=1
        else
            echo "Could not update the GRUB menu of the Linux system: run update-grub there"
        fi
    elif [ -n "$custom" ]; then
        edit_apply "$custom" "$CMDLINE" "$name"
        echo "Changed ${custom#"$m"} of the Linux system on this partition"
        edited=1
    fi
    [ "$edited" = 1 ] || si_die "Could not change the boot entries"
    sync
    si_umount "$m"
    si_progress 100 "Done"
}

# edit_cmdline <disk or partition>: CMDLINE is the new command line
edit_cmdline() {
    [ -b "/dev/block/$1" ] || si_die "No $1"
    if [ -f "/sys/class/block/$1/partition" ]; then
        edit_beside_write "$1"
    else
        edit_disk_write "$1"
    fi
}
