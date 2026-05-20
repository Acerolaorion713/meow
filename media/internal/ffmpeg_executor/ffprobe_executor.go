package ffmpeg_executor

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"os/exec"
)

type ProbeInfo struct {
	Duration  float64 `json:"duration"`
	Width     int     `json:"width"`
	Height    int     `json:"height"`
	CodecName string  `json:"codec_name"`
}

type FfprobeExecutor struct {
	binaryPath string
}

func NewFfprobeExecutor(binaryPath string) *FfprobeExecutor {
	return &FfprobeExecutor{binaryPath: binaryPath}
}

func (e *FfprobeExecutor) Probe(ctx context.Context, inputPath string, outputPath string) (ProbeInfo, error) {
	if _, err := exec.LookPath(e.binaryPath); err != nil {
		return ProbeInfo{}, err
	}
	if err := ctx.Err(); err != nil {
		return ProbeInfo{}, err
	}

	args := []string{
		"-v", "error",
		"-print_format", "json",
		"-show_format",
		"-show_streams",
		inputPath,
	}
	cmd := exec.CommandContext(ctx, e.binaryPath, args...)
	var stdout bytes.Buffer
	var stderr bytes.Buffer
	cmd.Stdout = &stdout
	cmd.Stderr = &stderr

	if err := cmd.Run(); err != nil {
		if cancelErr := ctx.Err(); cancelErr != nil {
			return ProbeInfo{}, cancelErr
		}
		return ProbeInfo{}, fmt.Errorf("ffprobe failed: %w: %s", err, summarize(stderr.String()))
	}

	if err := writeFile(outputPath, stdout.Bytes()); err != nil {
		return ProbeInfo{}, err
	}

	info, err := parseProbeInfo(stdout.Bytes())
	if err != nil {
		return ProbeInfo{}, err
	}
	return info, nil
}

func parseProbeInfo(data []byte) (ProbeInfo, error) {
	var payload struct {
		Format struct {
			Duration string `json:"duration"`
		} `json:"format"`
		Streams []struct {
			CodecType string `json:"codec_type"`
			CodecName string `json:"codec_name"`
			Width     int    `json:"width"`
			Height    int    `json:"height"`
		} `json:"streams"`
	}
	if err := json.Unmarshal(data, &payload); err != nil {
		return ProbeInfo{}, err
	}

	var info ProbeInfo
	if payload.Format.Duration != "" {
		if _, err := fmt.Sscanf(payload.Format.Duration, "%f", &info.Duration); err != nil {
			return ProbeInfo{}, err
		}
	}
	for _, stream := range payload.Streams {
		if stream.CodecType == "video" {
			info.Width = stream.Width
			info.Height = stream.Height
			info.CodecName = stream.CodecName
			break
		}
	}
	return info, nil
}
