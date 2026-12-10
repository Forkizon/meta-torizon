# Install a prebuilt, statically linked (musl) binary from a GitHub release.
#
# The release CI of the project publishes, for each tag, one archive per
# architecture:
#
#   https://github.com/<owner>/<name>/releases/download/<tag>/<name>-<tag>-<arch>.tar.gz
#
# with arch = amd64 | aarch64 | armv7, containing a single top-level directory
# <name>-<tag>-<arch>/ with:
#
#   <name>                   static musl binary, stripped, has .gnu_debuglink
#   <name>.debug             split debug info
#   sbom.cdx.json            CycloneDX SBOM
#   THIRD-PARTY-NOTICES.txt  license texts of everything linked in
#   LICENSE, VERSION
#
# Nothing is compiled. The binary is installed byte-identical to the one in
# the archive: Yocto must not strip it or split debug info again.
#
# The recipe sets:
#   PREBUILT_GH_OWNER                GitHub owner (user or organization)
#   PREBUILT_TAG                     release tag
#   SRC_URI[<arch>.sha256sum]        from the release's SHA256SUMS, per arch
#   PREBUILT_NOTICES_MD5[<arch>]     md5 of THIRD-PARTY-NOTICES.txt, per arch
#                                    (the linked crate set can differ per arch)
# and uses ${PREBUILT_NOTICES_MD5_SELECTED} in LIC_FILES_CHKSUM.

PREBUILT_NAME ?= "${BPN}"
PREBUILT_GH_OWNER ?= "torizon"
PREBUILT_TAG ?= ""

# Set by the anonymous function below from TARGET_ARCH and TUNE_FEATURES.
PREBUILT_ARCH = "unsupported"
PREBUILT_NOTICES_MD5_SELECTED = "${@d.getVarFlag('PREBUILT_NOTICES_MD5', d.getVar('PREBUILT_ARCH')) or ''}"

COMPATIBLE_HOST = "(x86_64|aarch64|arm).*-linux.*"

SRC_URI = "https://github.com/${PREBUILT_GH_OWNER}/${PREBUILT_NAME}/releases/download/${PREBUILT_TAG}/${PREBUILT_NAME}-${PREBUILT_TAG}-${PREBUILT_ARCH}.tar.gz;name=${PREBUILT_ARCH}"

S = "${UNPACKDIR}/${PREBUILT_NAME}-${PREBUILT_TAG}-${PREBUILT_ARCH}"

python __anonymous() {
    target_arch = d.getVar('TARGET_ARCH')
    # The armv7 release is ARMv7-A, hard-float: it does not run on ARMv6 or
    # soft-float machines.
    arch = {'x86_64': 'amd64', 'aarch64': 'aarch64', 'arm': 'armv7'}.get(target_arch)
    if not arch:
        raise bb.parse.SkipRecipe(
            "no prebuilt %s binary exists for MACHINE %s (TARGET_ARCH=%s); "
            "releases exist only for x86_64, aarch64 and arm"
            % (d.getVar('PREBUILT_NAME'), d.getVar('MACHINE'), target_arch))

    if not d.getVar('PREBUILT_TAG'):
        bb.fatal("%s: PREBUILT_TAG is not set" % d.getVar('PN'))
    if not d.getVarFlag('SRC_URI', '%s.sha256sum' % arch):
        bb.fatal("%s: SRC_URI[%s.sha256sum] is not set" % (d.getVar('PN'), arch))
    if not d.getVarFlag('PREBUILT_NOTICES_MD5', arch):
        bb.fatal("%s: PREBUILT_NOTICES_MD5[%s] is not set" % (d.getVar('PN'), arch))

    d.setVar('PREBUILT_ARCH', arch)
}

do_configure[noexec] = "1"
do_compile[noexec] = "1"

# The binary is already stripped and its debug info is shipped separately;
# the .gnu_debuglink in the binary checks a CRC of that exact debug file.
INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"
INSANE_SKIP:${PN} += "already-stripped"

do_install() {
    install -Dm 0755 ${S}/${PREBUILT_NAME} ${D}${bindir}/${PREBUILT_NAME}
    # gdb looks for the .gnu_debuglink name under /usr/lib/debug/<dir of binary>/
    install -Dm 0644 ${S}/${PREBUILT_NAME}.debug ${D}${prefix}/lib/debug${bindir}/${PREBUILT_NAME}.debug
    install -Dm 0644 ${S}/THIRD-PARTY-NOTICES.txt ${D}${docdir}/${BPN}/THIRD-PARTY-NOTICES.txt
    install -Dm 0644 ${S}/sbom.cdx.json ${D}${docdir}/${BPN}/sbom.cdx.json
}

FILES:${PN}-dbg += "${prefix}/lib/debug"

inherit deploy

do_deploy() {
    install -Dm 0644 ${S}/sbom.cdx.json \
        ${DEPLOYDIR}/${PREBUILT_NAME}-${PREBUILT_TAG}-${PREBUILT_ARCH}.sbom.cdx.json
}
# Run before do_package so that building an image that installs the package
# also deploys the SBOM next to the image (images do not run do_build of the
# packages they install).
addtask deploy after do_install before do_package do_build
