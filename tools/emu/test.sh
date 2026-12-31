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
fgs(){ adb shell dumpsys activity services $PKG | grep -E "AgentWorkService|isForeground" | head -3; adb shell dumpsys notification --noredact 2>/dev/null | grep -E "Chat trabalhando|android.text=" | grep -iE "trabalhando|pensando|escrevendo|tentativa|internet" | head -3; }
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
waitword(){ w=$1; n=$2; t=$3; s=0; while [ $s -lt $t ]; do c=$(count "$w"); [ "$c" -ge "$n" ] && { echo $s; return 0; }; sleep 5; s=$((s+5)); done; echo -1; return 1; }
newchat(){ adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; tapdesc "Nova conversa" || true; sleep 2; }
LONG(){ echo "Escreva%suma%slista%snumerada%sde%s1%sa%s30,%scada%sitem%scom%suma%sfrase%ssobre%so%sBrasil,%se%stermine%scom%sa%spalavra%s$1"; }

adb logcat -c
adb shell wm size 1080x2340; adb shell wm density 420; sleep 2
adb install -r -g "$APK" || log "FALHOU instalar"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell am start -W -n $PKG/.MainActivity; sleep 12
log "PRIMEIRA TELA (instalação nova)"; ui 60
if python3 tools/emu/ui.py texts /tmp/u.xml | grep -qi "kilo"; then log "RESULTADO abre no Kilo: SIM"; else log "RESULTADO abre no Kilo: NAO"; fi

# 0) conversa simples, tempo de resposta
t0=$(date +%s); send "Oi,%sresponda%sso%scom%sa%spalavra%sPRONTOZERO"
s=$(waitword PRONTOZERO 2 120); log "RESULTADO conversa simples: ${s}s (-1 = não terminou)"; ui 30

# 1) resposta longa e sair do app (HOME) no meio
newchat; send "$(LONG FIMHOME)"; sleep 4
log "durante a resposta:"; fgs
adb shell input keyevent KEYCODE_HOME; sleep 20
log "20s em segundo plano:"; adb shell dumpsys activity processes $PKG | grep -oE "isFrozen=[a-z]+|procState=[A-Z_]+|curProcState=[0-9]+" | head -4; fgs
s=$(waitword FIMHOME 2 240); log "RESULTADO resposta longa com HOME: ${s}s"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 5; log "voltou"; ui 20
sleep 5; log "serviço depois de terminar (deve sumir):"; fgs

# 2) Voltar no meio da resposta
newchat; send "$(LONG FIMVOLTAR)"; sleep 4
adb shell input keyevent KEYCODE_BACK; sleep 2
log "depois do Voltar:"; adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -2; fgs
s=$(waitword FIMVOLTAR 2 240); log "RESULTADO resposta longa com Voltar: ${s}s"

# 3) internet cai no meio por 60s
newchat; send "$(LONG FIMREDE)"; sleep 5
log "cortando a internet"; adb shell cmd connectivity airplane-mode enable; adb shell svc wifi disable; adb shell svc data disable
sleep 15; log "sem internet:"; ui 15; fgs
sleep 45; log "voltando a internet"; adb shell cmd connectivity airplane-mode disable; adb shell svc wifi enable; adb shell svc data enable
s=$(waitword FIMREDE 2 300); log "RESULTADO internet caiu 60s no meio: ${s}s"
prefs; grep -a -o -E "(interrompida|Não consegui conectar)[^\"]{0,80}" /tmp/p.pb | head -3
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; ui 25

# 4) app fechado à força no meio (como o Android matar o app)
newchat; send "$(LONG FIMFECHOU)"; sleep 4
log "fechando o app à força"; adb shell am force-stop $PKG; sleep 5
before=$(count FIMFECHOU); log "antes de abrir: $before"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 5; ui 15
s=$(waitword FIMFECHOU 2 240); log "RESULTADO fechou à força e abriu de novo: ${s}s"

# 5) pedido de mudança no GitHub: opções em botões, nada muda
newchat; send "Mude%so%stitulo%sdo%sREADME.md%sdo%srepositorio%sCysarnujon/Chat%spara%sChat%sTeste"
sleep 120; log "pedido de mudança:"; ui 40
if python3 tools/emu/ui.py texts /tmp/u.xml | grep -q "^1\. "; then log "RESULTADO botões de opção: APARECERAM"; else log "RESULTADO botões de opção: não apareceram (ver tela)"; fi

log "falhas do app:"; adb logcat -d -b crash | tail -60
adb logcat -d | grep -E "AndroidRuntime|FATAL|ANR in|ForegroundService" | head -30
