#!/usr/bin/env bash
# PreToolUse (Bash) : bloque un `git commit` si l'index contient des fichiers
# sensibles (.env, cles/certificats, identifiants) ou des fichiers qui
# auraient du etre ignores par .gitignore (ajoutes en force).
set -uo pipefail

cmd="$(node -e '
let d="";process.stdin.on("data",c=>d+=c).on("end",()=>{
  try{const j=JSON.parse(d);process.stdout.write(j.tool_input?.command||"");}catch(e){}
});')"

case "$cmd" in
  *"git commit"*) ;;
  *) exit 0 ;;
esac

staged="$(git diff --cached --name-only 2>/dev/null || true)"
[ -z "$staged" ] && exit 0

sensitive_pattern='(^|/)\.env($|\.[^/]*$)|\.pem$|\.key$|\.p12$|\.pfx$|(^|/)id_rsa|(^|/)id_ed25519|credentials.*\.(json|ya?ml)$|\.pgpass$|(^|/)\.npmrc$|(^|/)\.netrc$|secrets?\.(ya?ml|json)$|(^|/)\.aws/credentials$'

blocked=""
while IFS= read -r f; do
  [ -z "$f" ] && continue
  if echo "$f" | grep -Eiq "$sensitive_pattern"; then
    blocked="${blocked}${f} (motif sensible)"$'\n'
    continue
  fi
  if git check-ignore -q "$f" 2>/dev/null; then
    blocked="${blocked}${f} (ignore par .gitignore mais ajoute en force)"$'\n'
  fi
done <<EOF
$staged
EOF

if [ -n "$blocked" ]; then
  reason="Commit bloque : fichiers sensibles ou normalement ignores detectes dans l'index :
${blocked}
Retirez-les de l'index (git restore --staged <fichier>) ou confirmez explicitement qu'il n'y a pas de secret dedans avant de recommencer."
  REASON="$reason" node -e '
    process.stdout.write(JSON.stringify({
      hookSpecificOutput: {
        hookEventName: "PreToolUse",
        permissionDecision: "deny",
        permissionDecisionReason: process.env.REASON
      }
    }));
  '
  exit 0
fi

exit 0
