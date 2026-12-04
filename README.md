# Barebone Linux

A minimal, independent Linux distribution blueprint built with the
[Yocto Project](https://www.yoctoproject.org/). It ships only the essentials
and is meant to be **forked** as the starting point for your own distro.

| Component        | Provided by (OE-core recipe)        |
|------------------|-------------------------------------|
| Kernel           | `linux-yocto`                       |
| Bootloader       | `grub-efi` (UEFI)                   |
| Init / services  | `systemd`                           |
| C library        | `glibc`                             |
| Shell            | `bash`                              |
| Core utilities   | `coreutils`, `findutils`, `grep`, `sed` |
| Networking       | `iproute2`, `systemd-networkd` (DHCP)      |
| Remote access    | `openssh`                           |

There is **no BusyBox**: the image build fails if anything tries to pull it in.

Based on Yocto **6.0 "Wrynose"** (LTS), using plain OpenEmbedded-Core and
BitBake. It doesn't use the Poky distro. The only other layer is
`meta-yocto-bsp`, which supplies the standard generic hardware definitions
(`genericx86-64`).

## Layout

```
.github/workflows/      example CI: config check + full image build
kas/
  build.yml             base config: layers, distro, machine, image
  dev.yml               overlay: passwordless root (testing only)
meta-distro/
  conf/distro/distro.conf           distro policy + brand (name, features, providers)
  conf/layer.conf
  recipes/                          one folder per recipe
    packagegroup-system/            the whole userspace
    base-image/                     the image, plus efi-disk.wks (disk layout:
                                    GPT, ESP with GRUB + kernel, ext4 root)
```

All file, layer and recipe names are neutral. Nothing is named after the distro
or tied to this repository, so a fork never has to rename files. The distro's
name appears in only one place: the **Brand** block in `distro.conf`.

## Building

### Host requirements

A [supported Linux host](https://docs.yoctoproject.org/ref-manual/system-requirements.html),
~100 GB free disk, 8+ GB RAM. On Debian/Ubuntu:

```sh
sudo apt install build-essential chrpath cpio debianutils diffstat file gawk \
  gcc git iputils-ping libacl1 locales python3 python3-git python3-jinja2 \
  python3-pexpect python3-pip python3-subunit socat texinfo unzip wget xz-utils \
  zstd liblz4-tool python3-venv
```

On Ubuntu 24.04 and later, allow the unprivileged user namespaces BitBake
uses:

```sh
sudo sysctl -w kernel.apparmor_restrict_unprivileged_userns=0
# make it permanent:
echo 'kernel.apparmor_restrict_unprivileged_userns = 0' | \
  sudo tee /etc/sysctl.d/60-bitbake-userns.conf
```

Install [kas](https://kas.readthedocs.io), the build-config tool:

```sh
python3 -m venv ~/.venvs/kas && ~/.venvs/kas/bin/pip install kas
export PATH="$HOME/.venvs/kas/bin:$PATH"
```

You can also use `kas-container` with Docker or Podman. It skips the host
package list above.

### Build

```sh
kas build kas/build.yml                  # production image
kas build kas/build.yml:kas/dev.yml      # + passwordless root (testing)
```

Builds download prebuilt pieces from the Yocto Project's public mirror
whenever they match exactly, and compile only what isn't there. To build
everything locally, remove `SSTATE_MIRRORS` and `BB_HASHSERVE_UPSTREAM` from
`kas/build.yml`.

The default machine is `genericx86-64`, Yocto's standard machine for 64-bit
x86 PCs, servers and VMs. To build for a different machine without editing
any file, set `KAS_MACHINE`:

```sh
KAS_MACHINE=qemux86-64   kas build kas/build.yml
KAS_MACHINE=genericarm64 kas build kas/build.yml
```

The output goes to `build/tmp/deploy/images/<machine>/`. The main artifact is
`base-image-<machine>.rootfs.wic`, a bootable GPT disk image.

### Run on a PC

`genericx86-64` runs on any 64-bit x86 machine with UEFI firmware. Write the
`.wic` file to a USB stick or disk (replace `/dev/sdX` with your device, and
double-check it, because this erases it):

```sh
sudo dd if=build/tmp/deploy/images/genericx86-64/base-image-genericx86-64.rootfs.wic \
  of=/dev/sdX bs=4M status=progress conv=fsync
```

The machine includes `kernel-modules` and `linux-firmware` (firmware blobs for
Wi-Fi, GPUs and NICs). To leave the firmware out, add
`BAD_RECOMMENDATIONS += "linux-firmware"` to `base-image.bb`.

### Run in QEMU (x86-64)

```sh
kas shell kas/build.yml:kas/dev.yml \
  -c "runqemu base-image wic ovmf nographic slirp"
```

The boot sequence is OVMF (UEFI) → GRUB → kernel → systemd. Log in as `root`.
SSH is forwarded to host port 2222: `ssh -p 2222 root@localhost`.

For ARM64 machines (`genericarm64`, `qemuarm64`) the same GRUB-EFI disk is
produced. OE-core only builds OVMF for x86, so to boot it in QEMU you need
AArch64 UEFI firmware from your host (for example, `QEMU_EFI.fd` from the
`qemu-efi-aarch64` package).

### Logging in on a production image

Without `kas/dev.yml`, root has no password and cannot log in. Before you ship,
give the image a way in. Either add an SSH key in your own recipe, or set a
hashed password in `base-image.bb`:

```bitbake
inherit extrausers
# Generate with: openssl passwd -6
EXTRA_USERS_PARAMS = "usermod -p '<hash>' root;"
```

Escape every `$` in the hash as `\$`.

### Reproducible pins

`build.yml` tracks the `wrynose` and `2.18` branches. To freeze exact
commits for a release, run:

```sh
kas dump --lock --inplace kas/build.yml
```

## Continuous integration

Two example GitHub Actions workflows are in `.github/workflows/`:

| Workflow | Runs on | What it does |
|---|---|---|
| `check.yml` | every push and pull request | Parses the build for each machine and fails if the dependency graph is broken or contains BusyBox. Takes minutes. |
| `build-image.yml` | manually (Actions tab → *Build image*) and on `v*` tags | Full build. Caches downloads and shared state between runs, uploads the compressed disk image, and creates a GitHub Release for tags. |

GitHub's standard runners are tight for a full Yocto build: about 14 GB of
free disk before the workflow's cleanup step, and a 6-hour limit. The first
run may not finish. Later runs resume from the saved cache. For reliable
builds, point `runs-on` at a self-hosted runner with 100+ GB of disk.

## What's actually in the image

The packagegroup lists only the essentials above. A working systemd system also
needs a few hard runtime dependencies, which come in automatically:
`util-linux` (mount, agetty, fsck), `kmod`, `dbus`, `shadow`, `base-files`,
`base-passwd`, `netbase`, plus the libraries these link against. The QEMU
machines also add a few machine-specific packages through
`MACHINE_ESSENTIAL_EXTRA_RDEPENDS`.

## Networking

Networking uses systemd's stock configuration. `systemd-networkd` runs DHCP
on every wired interface through `/usr/lib/systemd/network/80-wired.network`
(from OE-core's `systemd-conf`). To configure a single system, put a
`.network` file in `/etc/systemd/network/`; files there take precedence. For
example, for a static address:

```ini
# /etc/systemd/network/10-static.network
[Match]
Name=enp1s0

[Network]
Address=192.168.1.50/24
Gateway=192.168.1.1
DNS=192.168.1.1
```

## Forking

1. **Rebrand.** Edit the Brand block in `meta-distro/conf/distro/distro.conf`:
   `DISTRO_ID` (a short lowercase id used in `/etc/os-release` and the
   toolchain name), `DISTRO_NAME`, `DISTRO_VERSION` and `DISTRO_CODENAME`.
   You don't need to rename any files.
2. **Add software.** Add packages to `packagegroup-system`, or create
   your own packagegroup and image that build on it. Pull in extra layers
   (`meta-openembedded`, BSP layers, …) by adding them under `repos:` in
   `kas/build.yml`.
3. **Enable features.** `DISTRO_FEATURES` is an explicit allow-list
   (`DISTRO_FEATURES_DEFAULTS` is cleared), set up for PCs and servers: PAM,
   predictable network interface names, systemd-resolved, UEFI. Add what you
   need, for example `wifi`, `bluetooth`, `wayland` or `x11`.
4. **Add hardware.** Add the board's BSP layer under `repos:` in
   `kas/build.yml` and change `machine:`, or try it first with
   `KAS_MACHINE=<board>`. The board must have UEFI firmware, because the
   distro boots through GRUB-EFI. For boards without UEFI, change
   `EFI_PROVIDER`/`WKS_FILE` or use U-Boot's built-in UEFI support.

## License

The metadata in this repository is released under the MIT license
(`meta-distro/COPYING.MIT`). Each package built from it keeps its own upstream
license. See `build/tmp/deploy/licenses/` after a build.
