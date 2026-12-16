#!/usr/bin/env bash
# Create one GitHub issue per unfinished task sheet in docs/taches.
# Idempotent: a task that already has an issue (open or closed) is skipped.
# Authentication comes from the local `gh` session; no token is handled here.
#
# Usage: scripts/create-issues.sh [--dry-run]
set -euo pipefail

REPO="koddyb/projet-studentp"
TASKS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../docs/taches" && pwd)"
declare -A DONE=([T-001]="PR #1" [T-003]="PR #2")

usage() {
  echo "Usage: $0 [--dry-run]" >&2
  exit 2
}

[[ $# -le 1 ]] || usage
dry_run=false
case "${1:-}" in
  "") ;;
  --dry-run) dry_run=true ;;
  *) usage ;;
esac

field() { # field <file> <name>
  sed -n "s/^- \*\*$2\*\* : //p" "$1"
}

# Index existing issues (any state) by task id. Assigned first so that a gh failure aborts.
existing="$(gh issue list --repo "$REPO" --state all --limit 1000 \
  --json number,title --jq '.[] | "\(.number)\t\(.title)"')"
declare -A issue_of=()
while IFS=$'\t' read -r number title; do
  if [[ $title =~ ^(T-[0-9]{3})([^0-9]|$) ]]; then
    issue_of[${BASH_REMATCH[1]}]=$number
  fi
done <<<"$existing"

# Existing labels are left untouched: only missing ones are created.
# GitHub label names are case-insensitive.
label_names="$(gh label list --repo "$REPO" --limit 1000 --json name --jq '.[].name')"
declare -A labels_ready=()
while IFS= read -r label; do
  [[ -n $label ]] && labels_ready[${label,,}]=1
done <<<"$label_names"

ensure_label() { # ensure_label <name> <color> <description>
  [[ -n ${labels_ready[$1]:-} ]] && return 0
  if $dry_run; then
    echo "label  $1: to create"
  else
    gh label create "$1" --repo "$REPO" --color "$2" --description "$3" >/dev/null
  fi
  labels_ready[$1]=1
}

created=0
skipped=0
for file in "$TASKS_DIR"/T-[0-9][0-9][0-9]-*.md; do
  name="$(basename "$file")"
  id="${name:0:5}"
  [[ -n ${DONE[$id]:-} ]] && continue

  if [[ -n ${issue_of[$id]:-} ]]; then
    echo "skip   $id: issue #${issue_of[$id]} already exists"
    skipped=$((skipped + 1))
    continue
  fi

  title="$(sed -n '1s/^# //p' "$file")"
  wave="$(field "$file" "Vague")"
  deps="$(field "$file" "Dépendances")"
  if [[ -z $title || -z $wave || -z $deps ]]; then
    echo "error: incomplete sheet $name" >&2
    exit 1
  fi

  deps_text="aucune"
  if [[ $deps != "aucune" ]]; then
    deps_text=""
    for dep in ${deps//,/ }; do
      if [[ -n ${DONE[$dep]:-} ]]; then
        ref="$dep (terminée, ${DONE[$dep]})"
      elif [[ -n ${issue_of[$dep]:-} ]]; then
        ref="$dep (#${issue_of[$dep]})"
      else
        ref="$dep"
      fi
      deps_text+="${deps_text:+, }$ref"
    done
  fi

  ensure_label "vague-$wave" "0e8a16" "Vague $wave"
  labels="vague-$wave"
  if grep -q "^Cette tâche touche une zone sensible" "$file"; then
    ensure_label "zone-sensible" "d73a4a" "Relecture métier en plus de la relecture code"
    labels+=",zone-sensible"
  fi

  body="Fiche : [docs/taches/$name](https://github.com/$REPO/blob/main/docs/taches/$name)

Dépendances : $deps_text

S'assigner cette issue avant de coder, puis écrire \`Closes #n\` dans la description de la PR (voir CONTRIBUTING.md)."

  if $dry_run; then
    echo "create $title [$labels] (dependencies: $deps_text)"
  else
    url="$(gh issue create --repo "$REPO" --title "$title" --body "$body" --label "$labels")"
    issue_of[$id]="${url##*/}"
    echo "create $title -> $url"
  fi
  created=$((created + 1))
done

if $dry_run; then
  echo "Dry run: $created issue(s) to create, $skipped already existing."
else
  echo "Done: $created issue(s) created, $skipped already existing."
fi
