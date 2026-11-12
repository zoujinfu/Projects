#!/usr/bin/env bash
# 重新生成 docs-architecture/images/ 下的全部图表（只出 SVG）
#
# 用法：
#   ./render.sh            # 全部重画
#   ./render.sh 01 04b     # 只重画文件名以这些前缀开头的图
#
# 为什么必须显式指定字体：
#   d2 默认字体 Source Sans Pro 没有中文字形。遇到汉字时 d2 会去系统找字体并
#   把字形字节累积进 SVG，图一大就报：
#     err: failed to compile ...: scene: retained font bytes exceed limit 67108864
#   所以这里显式指定一个含完整中文字形的 TTF。
#
# 为什么选 simhei.ttf 而不是 Deng.ttf：
#   思源/等线( Deng.ttf ) 在「跨嵌套容器且带标签的连线」上会算出 0 高度的
#   label，直接编译失败（labelDimensions has invalid value xx0）。
#   simhei.ttf 实测这类图全部正常。

set -euo pipefail

cd "$(dirname "$0")"

FONT="${D2_CJK_FONT:-/home/sky/.local/share/fonts/win-fonts/simhei.ttf}"
SRC_DIR="src"
OUT_DIR="images"

if [[ ! -f "$FONT" ]]; then
    echo "找不到中文字体：$FONT" >&2
    echo "请用 D2_CJK_FONT=/path/to/font.ttf 指定一个含中文字形的 TTF" >&2
    exit 1
fi

if ! command -v d2 >/dev/null 2>&1; then
    echo "未安装 d2，请先 pacman -S d2 或参考 https://d2lang.com" >&2
    exit 1
fi

mkdir -p "$OUT_DIR"

# 无参数时全部重画；有参数时按前缀过滤
patterns=("$@")
if (( ${#patterns[@]} == 0 )); then
    mapfile -t files < <(find "$SRC_DIR" -name '*.d2' | sort)
else
    mapfile -t files < <(
        for p in "${patterns[@]}"; do
            find "$SRC_DIR" -name "${p}*.d2"
        done | sort -u
    )
fi

if (( ${#files[@]} == 0 )); then
    echo "没有匹配到任何 .d2 文件" >&2
    exit 1
fi

render() {
    local src="$1" out="$2"
    d2 \
        --font-regular  "$FONT" \
        --font-bold     "$FONT" \
        --font-semibold "$FONT" \
        --font-italic   "$FONT" \
        --font-mono     "$FONT" \
        --pad=30 \
        "$src" "$out" 2>&1 | grep -vE '^info:' || true
}

fail=0
for src in "${files[@]}"; do
    base="$(basename "$src" .d2)"
    out="$OUT_DIR/$base.svg"
    if render "$src" "$out" | grep -q '^err'; then
        echo "✗ $base.svg 渲染失败"
        fail=$((fail + 1))
    else
        printf '✓ %-36s %s\n' "$base.svg" "$(du -h "$out" | cut -f1)"
    fi
done

echo
if (( fail > 0 )); then
    echo "有 $fail 个文件渲染失败" >&2
    exit 1
fi
echo "全部完成，共 ${#files[@]} 张图（SVG）"
