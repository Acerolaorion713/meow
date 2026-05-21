package subtitle_parser

import (
	"bufio"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"strings"
)

type SubtitleParser struct{}

func NewSubtitleParser() *SubtitleParser {
	return &SubtitleParser{}
}

func (p *SubtitleParser) ParseToWebVTT(sourcePath string, outputPath string) error {
	payload, err := os.ReadFile(sourcePath)
	if err != nil {
		return err
	}
	trimmed := strings.TrimSpace(string(payload))
	if trimmed == "" {
		return fmt.Errorf("subtitle is empty")
	}
	normalized, err := toWebVTT(trimmed)
	if err != nil {
		return err
	}
	if err := os.MkdirAll(filepath.Dir(outputPath), 0o755); err != nil {
		return err
	}
	return os.WriteFile(outputPath, []byte(normalized), 0o644)
}

func toWebVTT(input string) (string, error) {
	if strings.HasPrefix(input, "WEBVTT") {
		return normalizeVTT(input), nil
	}
	return convertSRTToVTT(input)
}

func normalizeVTT(input string) string {
	clean := strings.ReplaceAll(input, "\r\n", "\n")
	if !strings.HasPrefix(clean, "WEBVTT") {
		clean = "WEBVTT\n\n" + clean
	}
	if !strings.HasSuffix(clean, "\n") {
		clean += "\n"
	}
	return clean
}

var srtTimingLine = regexp.MustCompile(`^\d{2}:\d{2}:\d{2},\d{3}\s+-->\s+\d{2}:\d{2}:\d{2},\d{3}$`)

func convertSRTToVTT(input string) (string, error) {
	clean := strings.ReplaceAll(input, "\r\n", "\n")
	scanner := bufio.NewScanner(strings.NewReader(clean))
	lines := make([]string, 0, 32)
	for scanner.Scan() {
		lines = append(lines, scanner.Text())
	}
	if err := scanner.Err(); err != nil {
		return "", err
	}
	if len(lines) == 0 {
		return "", fmt.Errorf("subtitle is empty")
	}
	out := []string{"WEBVTT", ""}
	i := 0
	for i < len(lines) {
		for i < len(lines) && strings.TrimSpace(lines[i]) == "" {
			i++
		}
		if i >= len(lines) {
			break
		}
		if regexp.MustCompile(`^\d+$`).MatchString(strings.TrimSpace(lines[i])) {
			i++
		}
		if i >= len(lines) || !srtTimingLine.MatchString(strings.TrimSpace(lines[i])) {
			return "", fmt.Errorf("invalid srt timing line")
		}
		timing := strings.ReplaceAll(strings.TrimSpace(lines[i]), ",", ".")
		out = append(out, timing)
		i++
		hasText := false
		for i < len(lines) && strings.TrimSpace(lines[i]) != "" {
			hasText = true
			out = append(out, lines[i])
			i++
		}
		if !hasText {
			return "", fmt.Errorf("invalid srt subtitle block: missing text")
		}
		out = append(out, "")
	}
	if len(out) <= 2 {
		return "", fmt.Errorf("invalid srt subtitle content")
	}
	return strings.Join(out, "\n") + "\n", nil
}
