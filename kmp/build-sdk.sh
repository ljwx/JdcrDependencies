#!/usr/bin/env bash
# 由依赖少的模块开始，按顺序发布到独立的项目仓库。
set -euo pipefail
cd "$(dirname "$0")"
root="${JDCR_ROOT:-$(cd ../.. && pwd)}"
repo="${JDCR_REPO:-$(cd .. && pwd)/sdk-repo}"
version=$(awk -F '"' '/^sdk = / {print $2; exit}' gradle/jdcr.versions.toml)
[[ "$root" = /* && "$repo" = /* && -n "$version" ]] || { echo "请提供源码与 Maven 仓库绝对路径及固定 sdk 版本" >&2; exit 2; }
unset VERSION ARTIFACT GROUP
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"

sources=(
    "$root/JdcrDevelopBase" "$root/JdcrLogCommon" "$root/JdcrPermission"
    "$root/JdcrCompose" "$root/JdcrDatabase" "$root/JdcrFile"
    "$root/BlutoothCommon" "$root/JdcrImage" "$root/JdcrAudioRecord"
    "$root/CameraCommon" "$root/JdcrWebView"
    "${JDCR_HTTP:-$root/jdcrhttp}" "${JDCR_PLAYER:-$root/MediaPlayer}"
)
for src in "${sources[@]}"; do
    [[ -f "$src/gradlew" ]] || { echo "缺少源码 $src" >&2; exit 2; }
done
[[ -d "${sources[11]}/jdcrtransfer" && -d "${sources[12]}/player-view" ]] ||
    { echo "请指定 HTTP 与播放器的新版 KMP 工作目录" >&2; exit 2; }
mkdir -p "$repo"
for src in "${sources[@]}"; do
    echo "构建 $src"
    (cd "$src" && ./gradlew --no-configuration-cache --max-workers=2 \
        -Dmaven.repo.local="$repo" -PjdcrRepo="$repo" -Pversion="$version" publishToMavenLocal)
done
./verify.sh "$repo" "${sources[@]}"
