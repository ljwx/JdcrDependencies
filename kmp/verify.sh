#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
repo="${1:-$(cd .. && pwd)/sdk-repo}"
python3 verify.py "$repo" "${@:2}"
./gradlew --no-configuration-cache --max-workers=2 -PjdcrRepo="$repo" \
    testPermissionsDebugUnitTest assemblePermissionsDebug assembleMqttDebug assembleStandaloneDebug \
    assembleCombinedDebug verifySdkDependencies
for flavor in permissionsDebug mqttDebug standaloneDebug combinedDebug; do
    manifest=$(find "build/intermediates/merged_manifests/$flavor" -name AndroidManifest.xml -print -quit)
    test -s "$manifest"
    if [[ "$flavor" == mqttDebug ]]; then
        grep -q 'android.permission.INTERNET' "$manifest"
        if grep -Eq 'android.permission.CAMERA|android.permission.CHANGE_NETWORK_STATE|com.ditchoom.socket.NetworkMonitorInitializer' "$manifest"; then
            echo "只用 MQTT 不应申请相机、切换网络或安装网络监控" >&2
            exit 1
        fi
    fi
    if [[ $(grep -c 'android:name="com.jdcr.jdcrbase.JdcrBaseAppInitializer"' "$manifest") != 1 ]]; then
        echo "$flavor 应恰好注册一次 DevBase 上下文初始化器" >&2
        exit 1
    fi
done
