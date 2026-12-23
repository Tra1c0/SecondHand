#!/bin/bash
# Fetches the free data sets for build.py and checks them. Usage: make.sh <new empty directory>
# Needs: python3 with venv, curl, tar, unzip; about 1 GB on disk. The versions are fixed, the sums are those of the committed asset.
set -euo pipefail
W=$1; mkdir -p "$W"; cd "$W"
python3 -m venv venv
venv/bin/pip install -q --only-binary :all: numpy==2.5.5 scipy==1.18.1 h5py==3.16.0 msgpack==1.2.4
npm=https://registry.npmjs.org
curl -sSfLO $npm/cldr-annotations-full/-/cldr-annotations-full-49.0.0.tgz
curl -sSfLO $npm/cldr-annotations-derived-full/-/cldr-annotations-derived-full-49.0.0.tgz
curl -sSfLO $npm/emojilib/-/emojilib-4.0.3.tgz
curl -sSfLO $npm/emoogle-emoji-search-engine/-/emoogle-emoji-search-engine-1.0.2.tgz
curl -sSfLO https://files.pythonhosted.org/packages/24/61/62835c475d69872d30689f284497853fe33fe1d6dd18f57346d13305861d/wordfreq-3.1.1-py3-none-any.whl
curl -sSfLO https://conceptnet.s3.amazonaws.com/precomputed-data/2016/numberbatch/19.08/mini.h5
sha256sum -c - <<'SUMS'
ce415a4898da7a4ca755437de2593863c05045fc6b1649d8da5ee05fa3bdc33b  cldr-annotations-full-49.0.0.tgz
e83ab0348ec09f4b5bb27f658b9c424c9c8fbf512484b728903515b9f01c3c28  cldr-annotations-derived-full-49.0.0.tgz
7f9a6b43cff31d18985b7d65d11faba5bd971cbcc60020cf6d09322fbaaaf303  emojilib-4.0.3.tgz
0de1062bf20d3bac2d8aa79660c744b62d3aa25bc08a07f374c7d3004517036e  emoogle-emoji-search-engine-1.0.2.tgz
4b1c6ecffc6198be3396d5cf871c4423ca71c907c231348d352dd54d62b97473  wordfreq-3.1.1-py3-none-any.whl
15cff2f04a8987b2e8dfbcec76faf7275a95104dbd8ea7b4c428053a095513ad  mini.h5
SUMS
mkdir -p full derived wf
for l in de en es; do
  tar xzf cldr-annotations-full-49.0.0.tgz -C full package/annotations/$l/annotations.json
  tar xzf cldr-annotations-derived-full-49.0.0.tgz -C derived package/annotationsDerived/$l/annotations.json
  unzip -q -o -j wordfreq-3.1.1-py3-none-any.whl wordfreq/data/large_$l.msgpack.gz -d wf
done
