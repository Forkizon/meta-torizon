SUMMARY = "Torizon OS user accounts"
DESCRIPTION = "Set up user accounts for Torizon OS"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

EXCLUDE_FROM_WORLD = "1"
INHIBIT_DEFAULT_DEPS = "1"

ALLOW_EMPTY:${PN} = "1"

inherit useradd

USERADD_PACKAGES = "${PN}"

GROUPADD_PARAM:${PN} = "torizon"

# Login shell of the torizon user: kochlos where a kochlos binary exists
# (x86_64, aarch64, riscv64), otherwise the useradd default. Set it to
# another path, or to "" for the useradd default, to override.
# The torizon line in files/torizon-static-passwd (USERADD_UID_TABLES) must
# leave the shell field empty: useradd-staticids replaces -s with it otherwise.
TORIZON_USER_SHELL ??= "${@'${bindir}/kochlos' if d.getVar('TARGET_ARCH') in ('x86_64', 'aarch64', 'riscv64') else ''}"

TORIZON_USER_SHELL_ARG = "${@'-s ' + d.getVar('TORIZON_USER_SHELL') if d.getVar('TORIZON_USER_SHELL') else ''}"
RDEPENDS:${PN} += "${@'kochlos' if d.getVar('TORIZON_USER_SHELL') == d.expand('${bindir}/kochlos') else ''}"

# default password is 'torizon', generated with the following command: 'openssl passwd torizon'
USERADD_PARAM:${PN} = "-G adm,sudo,users,plugdev,audio,video,gpio,i2cdev,spidev,dialout,input,pwm -m -d /home/torizon ${TORIZON_USER_SHELL_ARG} -p GudJRR5U.mLp2 torizon"

pkg_postinst_ontarget:${PN} () {
    if [ ! -e /etc/.passwd_changed ]; then
        passwd -e torizon
        touch /etc/.passwd_changed
    fi
}
