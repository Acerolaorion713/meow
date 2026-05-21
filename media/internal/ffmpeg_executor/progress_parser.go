package ffmpeg_executor

import (
	"strconv"
	"strings"
)

type FfmpegProgressParser struct {
	durationSeconds float64
	lastProgress    int
}

func NewFfmpegProgressParser(durationSeconds float64) *FfmpegProgressParser {
	return &FfmpegProgressParser{durationSeconds: durationSeconds}
}

func (p *FfmpegProgressParser) ParseLine(line string) (int, bool) {
	if p.durationSeconds <= 0 {
		return 0, false
	}
	if !strings.HasPrefix(line, "out_time_ms=") {
		return 0, false
	}

	rawValue := strings.TrimPrefix(line, "out_time_ms=")
	outTimeMicroseconds, err := strconv.ParseFloat(rawValue, 64)
	if err != nil {
		return 0, false
	}

	progress := int((outTimeMicroseconds / 1000000 / p.durationSeconds) * 100)
	if progress > 99 {
		progress = 99
	}
	if progress < 0 {
		progress = 0
	}
	if progress <= p.lastProgress {
		return 0, false
	}

	p.lastProgress = progress
	return progress, true
}
