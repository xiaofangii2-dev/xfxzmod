#!/bin/bash

NODE_PATH=$(command -v node)
if [ -z "$NODE_PATH" ]; then
    echo "[STATUS] NODE_MISSING"
    exit 1
fi
echo "[STATUS] NODE_OK"

PROOT_PATH=$(command -v proot)
if [ -z "$PROOT_PATH" ]; then
    echo "[STATUS] PROOT_MISSING"
else
    echo "[STATUS] PROOT_OK"
fi

CHROOT_PATH=$(command -v chroot)

CONFIG_DIR=$(pwd)/config/xfxz
DEPENDS_DIR="$CONFIG_DIR/depends"
mkdir -p "$DEPENDS_DIR"

rm -f "$DEPENDS_DIR/node"
ln -s "$NODE_PATH" "$DEPENDS_DIR/node"

if [ -n "$PROOT_PATH" ]; then
    rm -f "$DEPENDS_DIR/proot"
    ln -s "$PROOT_PATH" "$DEPENDS_DIR/proot"
fi

if [ -n "$CHROOT_PATH" ]; then
    rm -f "$DEPENDS_DIR/chroot"
    ln -s "$CHROOT_PATH" "$DEPENDS_DIR/chroot"
fi

echo "[STATUS] LINKED_EXECUTABLES"
exit 0
