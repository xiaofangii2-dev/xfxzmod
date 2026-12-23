#!/bin/bash

USE_CHROOT=false
for arg in "$@"; do
    if [ "$arg" = "--use-chroot" ]; then
        USE_CHROOT=true
    fi
done

NODE_PATH=$(command -v node)
if [ -z "$NODE_PATH" ]; then
    echo "[STATUS] NODE_MISSING"
    exit 1
fi
echo "[STATUS] NODE_OK"

CONFIG_DIR=$(pwd)/config/xfxz
DEPENDS_DIR="$CONFIG_DIR/depends"
mkdir -p "$DEPENDS_DIR"

rm -f "$DEPENDS_DIR/node"
ln -s "$NODE_PATH" "$DEPENDS_DIR/node"

if [ "$USE_CHROOT" = true ]; then
    CHROOT_PATH=$(command -v chroot)
    if [ -z "$CHROOT_PATH" ]; then
        echo "[STATUS] CHROOT_MISSING"
        exit 1
    fi
    echo "[STATUS] CHROOT_OK"
    rm -f "$DEPENDS_DIR/chroot"
    ln -s "$CHROOT_PATH" "$DEPENDS_DIR/chroot"
else
    PROOT_PATH=$(command -v proot)
    if [ -z "$PROOT_PATH" ]; then
        echo "[STATUS] PROOT_MISSING"
        exit 1
    fi
    echo "[STATUS] PROOT_OK"
    rm -f "$DEPENDS_DIR/proot"
    ln -s "$PROOT_PATH" "$DEPENDS_DIR/proot"
fi

echo "[STATUS] LINKED_EXECUTABLES"
exit 0
