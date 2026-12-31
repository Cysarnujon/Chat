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
log "PRIMEIRA TELA (instalação nova)"; ui 60
if python3 tools/emu/ui.py texts /tmp/u.xml | grep -qi "kilo"; then log "RESULTADO abre no Kilo: SIM"; else log "RESULTADO abre no Kilo: NAO"; fi

# 0) conversa simples, tempo de resposta
b=$(count PRONTOZERO); t0=$(date +%s); send "Oi,%sresponda%sso%scom%sa%spalavra%sPRONTOZERO"; b=$((b+1))
s=$(waitword PRONTOZERO $b 120); log "RESULTADO conversa simples: resposta salva $(( $(date +%s) - t0 ))s depois de tocar em enviar (limite 120)"; ui 30

# 1) resposta longa e sair do app (HOME) no meio
newchat; send "$(LONG FIMHOME)"; b=$(count FIMHOME); sleep 4
log "durante a resposta:"; fgs
adb shell input keyevent KEYCODE_HOME; sleep 20
log "20s em segundo plano:"; adb shell dumpsys activity processes $PKG | grep -oE "isFrozen=[a-z]+|procState=[A-Z_]+|curProcState=[0-9]+" | head -4; fgs
s=$(waitword FIMHOME $b 300); log "RESULTADO resposta longa com HOME: ${s}s"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 5; log "voltou"; ui 20
sleep 5; log "serviço depois de terminar (deve sumir):"; fgs

# 2) Voltar no meio da resposta
newchat; send "$(LONG FIMVOLTAR)"; b=$(count FIMVOLTAR); sleep 4
# 1º Voltar fecha o teclado, 2º Voltar é o que fechava a tela antes.
adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 2
log "depois do Voltar:"; adb shell dumpsys window | grep -E "mCurrentFocus" | head -1; fgs
sleep 10; log "10s depois do Voltar:"; fgs
s=$(waitword FIMVOLTAR $b 300); log "RESULTADO resposta longa com Voltar: ${s}s"

# 2b) tela desligada no meio
newchat; send "$(LONG FIMTELA)"; b=$(count FIMTELA); sleep 4
log "desligando a tela"; adb shell input keyevent KEYCODE_SLEEP; sleep 30
log "30s com a tela desligada:"; fgs
s=$(waitword FIMTELA $b 300); log "RESULTADO resposta longa com a tela desligada: ${s}s"
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 2

# 3) internet cai no meio por 60s
newchat; send "$(LONG FIMREDE)"; b=$(count FIMREDE); sleep 5
log "cortando a internet"; adb shell cmd connectivity airplane-mode enable; adb shell svc wifi disable; adb shell svc data disable
sleep 15; log "sem internet:"; ui 15; fgs
sleep 45; log "voltando a internet"; adb shell cmd connectivity airplane-mode disable; adb shell svc wifi enable; adb shell svc data enable
s=$(waitword FIMREDE $b 400); log "RESULTADO internet caiu 60s no meio: ${s}s"
prefs; grep -a -o -E "(interrompida|Não consegui conectar)[^\"]{0,80}" /tmp/p.pb | head -3
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; ui 25

# 4) app fechado à força no meio (como o Android matar o app)
newchat; send "$(LONG FIMFECHOU)"; b=$(count FIMFECHOU); sleep 4
log "fechando o app à força"; adb shell am force-stop $PKG; sleep 5
before=$(count FIMFECHOU); log "antes de abrir: $before"
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 5; ui 15
s=$(waitword FIMFECHOU $b 300); log "RESULTADO fechou à força e abriu de novo: ${s}s"

# 5) opções em botões: conversa gravada com a parada do Principal
adb shell am force-stop $PKG; sleep 2
NOW=$(( $(date +%s) * 1000 ))
CONV='[{"id":"c-opcoes","title":"Teste opcoes","updatedAt":'$NOW',"folders":[],"messages":[{"id":"u1","role":"user","text":"mude o README","createdAt":'$NOW'},{"id":"a1","role":"assistant","text":"Vou trocar o titulo do README.\n\nAntes de mudar qualquer coisa, escolha uma opção:\n1. Fazer a mudança: trocar o titulo\n2. Só me mostrar o que mudaria, sem mudar nada\n3. Não fazer nada agora\n\nToque numa opção ou responda com o número. Nada foi mudado ainda.","createdAt":'$NOW'}]}]'
python3 tools/emu/pb.py provider_id=kilo model_kilo=nvidia/nemotron-3.5-super-vl:free agent_id=principal "conversations_json=$CONV" > /tmp/prefs.pb
adb exec-in run-as $PKG sh -c 'mkdir -p files/datastore; cat > files/datastore/chat_prefs.preferences_pb' < /tmp/prefs.pb
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 8
tapdesc "Abrir barra lateral"; sleep 2; tapdesc "Teste opcoes"; sleep 4
log "conversa com opções:"; ui 40
if python3 tools/emu/ui.py texts /tmp/u.xml | grep -q "^2\. Só me mostrar"; then log "RESULTADO botões de opção: APARECERAM"; else log "RESULTADO botões de opção: NAO apareceram"; fi
tapdesc "2. Só me mostrar o que mudaria, sem mudar nada"; sleep 3
log "depois de tocar na opção 2:"; ui 40

log "falhas do app:"; adb logcat -d -b crash | tail -60
adb logcat -d | grep -E "AndroidRuntime|FATAL|ANR in|ForegroundService" | head -30
