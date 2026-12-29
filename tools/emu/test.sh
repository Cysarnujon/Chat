#!/bin/bash
# Teste no emulador: $1 = apk, $2 = rótulo
APK=$1; L=$2; PKG=com.cysarnujon.chat
set +e
log(){ echo "### [$L] $*"; }
ui(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > /tmp/u.xml; python3 tools/emu/ui.py texts /tmp/u.xml | head -60; }
tapdesc(){ c=$(adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > /tmp/u.xml; python3 tools/emu/ui.py find /tmp/u.xml "$1"); log "toque em '$1': $c"; [ -n "$c" ] && adb shell input tap $c; }
crashes(){ adb logcat -d -b crash | tail -80; }
send(){
  tapdesc "Mensagem..."; sleep 1
  adb shell input text "$1"; sleep 2
  for i in 1 2 3 4; do
    tapdesc "Enviar"; sleep 3
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > /tmp/u.xml
    if python3 tools/emu/ui.py texts /tmp/u.xml | grep -q "^Mensagem...$"; then log "mensagem enviada (tentativa $i)"; return 0; fi
    adb shell input keyevent KEYCODE_TAB; sleep 1
  done
  log "NAO consegui enviar a mensagem"; python3 tools/emu/ui.py dump /tmp/u.xml | head -40
}
adb logcat -c
adb shell wm size 1080x2340; adb shell wm density 420; sleep 2
adb install -r -g "$APK" || log "FALHOU instalar"
adb shell am start -W -n $PKG/.MainActivity; sleep 10
log "primeira tela"; ui
adb shell am force-stop $PKG
python3 tools/emu/pb.py provider_id=kilo agent_id=conversa > /tmp/prefs.pb
adb exec-in run-as $PKG sh -c 'mkdir -p files/datastore; cat > files/datastore/chat_prefs.preferences_pb' < /tmp/prefs.pb
adb shell am start -W -n $PKG/.MainActivity; sleep 10
log "tela com Kilo"; ui
# 1) resposta longa e sair do app no meio
send "Escreva%suma%slista%snumerada%sde%s1%sa%s40,%scada%sitem%scom%suma%sfrase%ssobre%so%sBrasil,%se%stermine%scom%sa%spalavra%sFIMDALISTA"
sleep 3
log "saindo do app (HOME) no meio da resposta"
adb shell input keyevent KEYCODE_HOME
sleep 30
log "30s em segundo plano:"; adb shell dumpsys activity processes $PKG | grep -oE "isFrozen=[a-z]+|curProcState=[0-9]+" | head -3
sleep 120
log "processo em segundo plano:"
adb shell dumpsys activity processes $PKG | grep -iE "frozen|procState|curProcState|setProcState" | head -10
adb shell dumpsys jobscheduler | grep -iE "cysarnujon.*(KeepAlive|SystemJobService)|chat_mantem" | head -5
adb shell am start -W -n $PKG/.MainActivity; sleep 25
log "voltou ao app"; ui
adb exec-out run-as $PKG cat files/datastore/chat_prefs.preferences_pb > /tmp/after.pb
if grep -a -q "FIMDALISTA" /tmp/after.pb; then
  n=$(grep -a -o "FIMDALISTA" /tmp/after.pb | wc -l); log "RESULTADO resposta longa em segundo plano: TERMINOU ($n ocorrencias)"
else log "RESULTADO resposta longa em segundo plano: NAO TERMINOU"; fi
grep -a -o -E "(interrompida|conectar|Erro do|recusou|Limite)[^\"]{0,120}" /tmp/after.pb | head -5
# 2) agente Código lendo o GitHub sem token
send "Leia%so%sREADME.md%sdo%srepositorio%sCysarnujon/Chat%se%sme%sdiga%sa%sversao%smais%snova"; sleep 60
log "resposta sobre o README"; ui
log "crashes ate aqui"; crashes
# 3) varredura de telas com monkey
adb shell monkey -p $PKG --pct-syskeys 0 --throttle 250 -s 42 -v 2500 > /tmp/monkey.txt 2>&1
log "monkey: $(grep -E 'Events injected|CRASH|ANR|Monkey aborted' /tmp/monkey.txt | head -5)"
grep -A40 "// CRASH" /tmp/monkey.txt | head -80
log "crashes finais"; crashes
adb logcat -d | grep -E "AndroidRuntime|FATAL|ANR in" | head -40
