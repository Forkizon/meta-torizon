SUMMARY = "kochlos: AI shell harness"
DESCRIPTION = "\
    A shell where every line is either run as a command in a persistent \
    bash, zsh or xonsh session, or treated as natural language that an AI \
    model turns into a command. On a device paired with Torizon Cloud the \
    AI works with no setup, through the kochlos-torizon agent service. \
"
HOMEPAGE = "https://github.com/gaiaBuildSystem/kochlos-release"
BUGTRACKER = "https://github.com/gaiaBuildSystem/kochlos-release/issues"

# Proprietary, (c) Gaia (Matheus Castello). Added to Torizon by the author.
# Review LICENSE.md whenever KOCHLOS_TAG changes.
# "Proprietary" is a generic license in oe-core (common-licenses), and
# NO_GENERIC_LICENSE on a generic license is a QA error (license-no-generic):
# use a kochlos-specific name whose text is the fetched LICENSE.md.
LICENSE = "Proprietary-kochlos"
NO_GENERIC_LICENSE[Proprietary-kochlos] = "kochlos-${KOCHLOS_TAG}-LICENSE.md"
LIC_FILES_CHKSUM = "file://kochlos-${KOCHLOS_TAG}-LICENSE.md;md5=adad2dc0ad5185411c1d312d53dbfa12"

# Prebuilt static binary (Zig, standard library only, no libc) from the
# GitHub release. Releases are tagged with the short commit hash of the
# source and publish one bare binary per architecture: kochlos.<arch>.
KOCHLOS_TAG = "e94e7c2"
PV = "0.0.0+git${KOCHLOS_TAG}"

KOCHLOS_RELEASE_URI = "https://github.com/gaiaBuildSystem/kochlos-release"

# Set by the anonymous function below from TARGET_ARCH.
KOCHLOS_ARCH = "unsupported"

# The release names are the same for every tag: downloadfilename keeps
# each version apart in DL_DIR.
SRC_URI = " \
    ${KOCHLOS_RELEASE_URI}/releases/download/${KOCHLOS_TAG}/kochlos.${KOCHLOS_ARCH};name=${KOCHLOS_ARCH};downloadfilename=kochlos-${KOCHLOS_TAG}.${KOCHLOS_ARCH} \
    https://raw.githubusercontent.com/gaiaBuildSystem/kochlos-release/${KOCHLOS_TAG}/LICENSE.md;name=license;downloadfilename=kochlos-${KOCHLOS_TAG}-LICENSE.md \
    file://kochlos-torizon.service \
"
SRC_URI[amd64.sha256sum] = "ef6c5b1522830483b1f1eb6f2bb7b37c7d0ff7293e5176af7a4e3b1dc48d2dfd"
SRC_URI[arm64.sha256sum] = "82b52bca7e71749729a1adc4215c8f0f80f9c723d6f50ba0a35c194d17435cf4"
SRC_URI[riscv64.sha256sum] = "52a022c41b4233dec57b2f97d24b69d4eec2232d7f8639bd490c7fcffe6d1d4d"
SRC_URI[license.sha256sum] = "2850054bb268c38d0bc5427c81e5024b6c16597b0e65dfb0611f021f27c3a15b"

S = "${UNPACKDIR}"

COMPATIBLE_HOST = "(x86_64|aarch64|riscv64).*-linux.*"

python __anonymous() {
    target_arch = d.getVar('TARGET_ARCH')
    arch = {'x86_64': 'amd64', 'aarch64': 'arm64', 'riscv64': 'riscv64'}.get(target_arch)
    if not arch:
        raise bb.parse.SkipRecipe(
            "no prebuilt kochlos binary exists for MACHINE %s (TARGET_ARCH=%s); "
            "releases exist only for x86_64, aarch64 and riscv64"
            % (d.getVar('MACHINE'), target_arch))
    d.setVar('KOCHLOS_ARCH', arch)
}

inherit systemd

do_configure[noexec] = "1"
do_compile[noexec] = "1"

# Install the release binary byte-identical: it is already stripped and has
# no debug info to split.
INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"
INSANE_SKIP:${PN} += "already-stripped"

do_install() {
    install -Dm 0755 ${S}/kochlos-${KOCHLOS_TAG}.${KOCHLOS_ARCH} ${D}${bindir}/kochlos
    install -Dm 0644 ${S}/kochlos-${KOCHLOS_TAG}-LICENSE.md ${D}${docdir}/${BPN}/LICENSE.md
    install -Dm 0644 ${S}/kochlos-torizon.service ${D}${systemd_system_unitdir}/kochlos-torizon.service
}

SYSTEMD_SERVICE:${PN} = "kochlos-torizon.service"

# The Torizon agent checks the device pairing with curl.
RDEPENDS:${PN} += "curl"

# kochlos is a login shell (see torizon-users): list it in /etc/shells.
pkg_postinst:${PN} () {
    grep -q "^${bindir}/kochlos$" $D${sysconfdir}/shells || echo ${bindir}/kochlos >> $D${sysconfdir}/shells
}

pkg_postrm:${PN} () {
    printf "$(grep -v "^${bindir}/kochlos$" $D${sysconfdir}/shells)\n" > $D${sysconfdir}/shells
}
