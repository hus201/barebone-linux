SUMMARY = "Base system"
DESCRIPTION = "The complete user space of the distro: systemd, glibc, \
Bash, GNU coreutils/findutils/grep/sed, iproute2 and OpenSSH. Anything not \
listed here arrives only as a hard dependency of something that is."
LICENSE = "MIT"

# Machine-specific RDEPENDS (kernel image, firmware) make this machine-specific.
PACKAGE_ARCH = "${MACHINE_ARCH}"

inherit packagegroup

PACKAGES = "${PN} ${PN}-ssh"

RDEPENDS:${PN} = "\
    base-files \
    base-passwd \
    netbase \
    ${VIRTUAL-RUNTIME_init_manager} \
    ${VIRTUAL-RUNTIME_dev_manager} \
    ${VIRTUAL-RUNTIME_login_manager} \
    ${VIRTUAL-RUNTIME_update-alternatives} \
    shadow \
    bash \
    coreutils \
    findutils \
    grep \
    sed \
    iproute2 \
    systemd-networkd \
    systemd-conf \
    ${PN}-ssh \
    ${MACHINE_ESSENTIAL_EXTRA_RDEPENDS} \
    ${MACHINE_EXTRA_RDEPENDS} \
"

# Machine-recommended extras (kernel modules, firmware, ...). Leave one out of
# an image with BAD_RECOMMENDATIONS, e.g. BAD_RECOMMENDATIONS += "linux-firmware".
RRECOMMENDS:${PN} = "\
    ${MACHINE_ESSENTIAL_EXTRA_RRECOMMENDS} \
    ${MACHINE_EXTRA_RRECOMMENDS} \
"

SUMMARY:${PN}-ssh = "OpenSSH client and server"
RDEPENDS:${PN}-ssh = "\
    openssh-sshd \
    openssh-ssh \
    openssh-scp \
    openssh-keygen \
    openssh-sftp-server \
"
