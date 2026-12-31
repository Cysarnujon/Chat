#!/bin/bash
# Teste temporário da v3.23.50 no emulador, do jeito que ele usa:
# instalação nova (abre no Kilo, agente Principal), resposta longa
# saindo do app, Voltar no meio, internet caindo no meio, app fechado
# no meio e as opções antes de mudar o GitHub.
APK=$1; PKG=com.cysarnujon.chat
set +e
log(){ echo "### $(date +%H:%M:%S) $*"; }
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > /tmp/u.xml; }
ui(){ dump; python3 tools/emu/ui.py texts /tmp/u.xml | head -${1:-50}; }
tapdesc(){ dump; c=$(python3 tools/emu/ui.py find /tmp/u.xml "$1"); log "toque em '$1': $c"; [ -n "$c" ] && adb shell input tap $c; }
prefs(){ adb exec-out run-as $PKG cat files/datastore/chat_prefs.preferences_pb > /tmp/p.pb 2>/dev/null; }
count(){ prefs; grep -a -o "$1" /tmp/p.pb | wc -l; }
fgs(){ adb shell dumpsys activity services $PKG | grep -E "ServiceRecord|isForeground|foregroundId" | head -4; adb shell dumpsys notification --noredact 2>/dev/null | grep -E "android.title=|android.text=" | grep -B1 -A1 -i "trabalhando" | head -4; adb shell dumpsys activity processes $PKG | grep -oE "curProcState=[0-9]+|isFrozen=[a-z]+" | head -2; }
send(){
  tapdesc "Mensagem..."; sleep 1
  adb shell input text "$1"; sleep 2
  for i in 1 2 3 4; do
    tapdesc "Enviar"; sleep 3
    dump
    if python3 tools/emu/ui.py texts /tmp/u.xml | grep -q "^Mensagem...$"; then log "mensagem enviada (tentativa $i)"; return 0; fi
    adb shell input keyevent KEYCODE_TAB; sleep 1
  done
  log "NAO consegui enviar"; python3 tools/emu/ui.py dump /tmp/u.xml | head -40; return 1
}
# Espera a palavra aparecer N vezes na conversa salva (até T segundos).
# Espera a palavra aparecer mais vezes que a base (a resposta salva).
waitword(){ w=$1; base=$2; t=$3; s=0; while [ $s -lt $t ]; do c=$(count "$w"); [ "$c" -gt "$base" ] && { echo $s; return 0; }; sleep 5; s=$((s+5)); done; echo -1; return 1; }
newchat(){ adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; tapdesc "Nova conversa" || true; sleep 2; }
LONG(){ echo "Escreva%suma%slista%snumerada%sde%s1%sa%s100,%scada%sitem%scom%sduas%sfrases%slongas%ssobre%sum%sestado%sou%scidade%sdo%sBrasil,%se%sso%sno%sfim%sescreva%sa%spalavra%s$1"; }


adb logcat -c
adb shell wm size 1080x2340; adb shell wm density 420; sleep 2
adb install -r -g "$APK" || log "FALHOU instalar"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell am start -W -n $PKG/.MainActivity; sleep 12
for r in 1 2 3; do
  newchat; ba=$(count '"role":"assistant"'); send "$(LONG FIMHOME$r)"; sleep 3; b=$(count FIMHOME$r); log "pedido salvo: $b"; t0=$(date +%s); sleep 4
  adb shell input keyevent KEYCODE_HOME
  s=-1; while [ $(( $(date +%s) - t0 )) -lt 420 ]; do
    a=$(count '"role":"assistant"'); svc=$(adb shell dumpsys activity services $PKG | grep -c AgentWorkService)
    if [ "$a" -gt "$ba" ] && [ "$svc" -eq 0 ]; then s=$(( $(date +%s) - t0 )); break; fi
    el=$(( $(date +%s) - t0 )); [ $((el % 60)) -lt 12 ] && log "  ${el}s: respostas=$a (antes $ba) servico=$svc $(adb shell dumpsys activity processes $PKG | grep -oE 'curProcState=[0-9]+|isFrozen=[a-z]+' | head -2 | tr '\n' ' ')"
    sleep 10
  done
  st=$(adb shell dumpsys activity processes $PKG | grep -oE "curProcState=[0-9]+|isFrozen=[a-z]+" | head -2 | tr '\n' ' ')
  log "RESULTADO HOME rodada $r: resposta salva com o app fora em ${s}s; palavra final: $(count FIMHOME$r) (antes $b); $st"
  prefs; python3 - <<'PY'
import re
d=open('/tmp/p.pb','rb').read().decode('utf-8','ignore')
m=re.findall(r'"role":"assistant","text":"(.{0,80})', d)
print("### ultima resposta:", (m[-1] if m else "?"))
t=re.findall(r'"role":"assistant","text":"((?:[^"\\]|\\.)*)"', d)
print("### tamanho da ultima resposta:", len(t[-1]) if t else 0, "| fim:", (t[-1][-120:] if t else ""))
PY
  adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 5; log "tela ao voltar:"; ui 12
done
adb logcat -d -b crash | tail -30
