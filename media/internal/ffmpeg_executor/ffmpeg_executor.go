package ffmpeg_executor

import (
	"bufio"
	"bytes"
	"context"
	"fmt"
	"os/exec"
)

type FfmpegExecutor struct {
	binaryPath string
}

func NewFfmpegExecutor(binaryPath string) *FfmpegExecutor {
	return &FfmpegExecutor{binaryPath: binaryPath}
}

func (e *FfmpegExecutor) TranscodeHls720p(ctx context.Context, request TranscodeHlsRequest, onProgress func(int) error) error {
	if _, err := exec.LookPath(e.binaryPath); err != nil {
		return err
	}
	if err := ctx.Err(); err != nil {
		return err
	}

	args := []string{
		"-y",
		"-i", request.InputPath,
		"-vf", "scale=-2:min(720\\,ih)",
		"-c:v", "libx264",
		"-c:a", "aac",
		"-hls_time", "4",
		"-hls_playlist_type", "vod",
		"-hls_segment_filename", request.SegmentPath,
		"-progress", "pipe:1",
		request.PlaylistPath,
	}
	cmd := exec.CommandContext(ctx, e.binaryPath, args...)
	stdout, err := cmd.StdoutPipe()
	if err != nil {
		return err
	}
	var stderr bytes.Buffer
	cmd.Stderr = &stderr

	if err := cmd.Start(); err != nil {
		return err
	}

	parser := NewFfmpegProgressParser(request.DurationSeconds)
	scanner := bufio.NewScanner(stdout)
	for scanner.Scan() {
		progress, ok := parser.ParseLine(scanner.Text())
		if ok && onProgress != nil {
			if err := onProgress(progress); err != nil {
				return err
			}
		}
	}
	if err := scanner.Err(); err != nil {
		if cancelErr := ctx.Err(); cancelErr != nil {
			return cancelErr
		}
		return err
	}

	if err := cmd.Wait(); err != nil {
		if cancelErr := ctx.Err(); cancelErr != nil {
			return cancelErr
		}
		return fmt.Errorf("ffmpeg failed: %w: %s", err, summarize(stderr.String()))
	}
	return nil
}

type TranscodeHlsRequest struct {
	InputPath       string
	PlaylistPath    string
	SegmentPath     string
	DurationSeconds float64
}
