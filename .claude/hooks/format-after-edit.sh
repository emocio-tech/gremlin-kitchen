#!/usr/bin/env bash
# PostToolUse (Write|Edit) : formate automatiquement le fichier modifie.
# Java (Maven, detecte via pom.xml) -> mvn spotless:apply
# Angular (detecte via angular.json) -> prettier --write puis ng lint --fix
set -uo pipefail

file="$(node -e '
let d="";process.stdin.on("data",c=>d+=c).on("end",()=>{
  try{const j=JSON.parse(d);process.stdout.write(j.tool_response?.filePath||j.tool_input?.file_path||"");}catch(e){}
});')"

[ -z "$file" ] && exit 0
[ -f "$file" ] || exit 0

find_up() {
  # find_up <start_dir> <marker_file>
  local dir="$1"
  local marker="$2"
  while [ "$dir" != "." ] && [ "$dir" != "/" ] && [ -n "$dir" ]; do
    if [ -f "$dir/$marker" ]; then
      echo "$dir"
      return 0
    fi
    dir="$(dirname "$dir")"
  done
  return 1
}

case "$file" in
  *.java)
    root="$(find_up "$(dirname "$file")" pom.xml)" || exit 0
    (cd "$root" && mvn -q -o spotless:apply) >/dev/null 2>&1 || (cd "$root" && mvn -q spotless:apply) >/dev/null 2>&1 || true
    ;;
  *.ts|*.html|*.scss|*.css|*.js)
    root="$(find_up "$(dirname "$file")" angular.json)" || exit 0
    (cd "$root" && npx --no-install prettier --write "$file") >/dev/null 2>&1 || true
    (cd "$root" && npx --no-install ng lint --fix) >/dev/null 2>&1 || true
    ;;
  *)
    exit 0
    ;;
esac

exit 0
