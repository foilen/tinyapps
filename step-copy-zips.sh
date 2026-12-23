#!/bin/bash

set -e

RUN_PATH="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
cd $RUN_PATH

echo ----[ Copy to apps/ ]----
mkdir -p apps
find -type f | grep -e '.zip$' -e '-app\.jar$' | xargs -I{} mv -v {} apps/
