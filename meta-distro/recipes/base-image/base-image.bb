SUMMARY = "Base image"
DESCRIPTION = "Bootable root filesystem containing only the base \
system. Use it as-is or as the starting point for your own image."
LICENSE = "MIT"

inherit core-image

# Replace core-image's defaults (packagegroup-core-boot pulls BusyBox).
IMAGE_INSTALL = "packagegroup-system ${CORE_IMAGE_EXTRA_INSTALL}"
IMAGE_LINGUAS = ""

# Bootable GPT disk: an EFI system partition holding GRUB, grub.cfg and the
# kernel, plus the ext4 root filesystem. See efi-disk.wks next to this recipe.
IMAGE_FSTYPES += "wic"
WKS_FILE = "efi-disk.wks"

# UEFI firmware (OVMF) so `runqemu ... wic ovmf` can boot the disk.
EXTRA_IMAGEDEPENDS:append:x86-64 = " ovmf"

# The distro ships no BusyBox. If any package ever pulls it in, fail the image
# build instead of shipping it silently.
PACKAGE_EXCLUDE = "busybox"
