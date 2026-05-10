package frame_rpc

import (
	"bytes"
	"encoding/binary"
	"errors"
	"io"
	"strings"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/media_proto"
)

type partialWriter struct {
	buffer bytes.Buffer
	limit  int
}

func (w *partialWriter) Write(data []byte) (int, error) {
	if len(data) > w.limit {
		data = data[:w.limit]
	}
	return w.buffer.Write(data)
}

type shortWriter struct{}

func (w shortWriter) Write(_ []byte) (int, error) {
	return 0, nil
}

func TestWriteReadFrameRoundTrip(t *testing.T) {
	var buffer bytes.Buffer
	want := []byte("hello frame")

	if err := WriteFrame(&buffer, want); err != nil {
		t.Fatalf("WriteFrame() error = %v", err)
	}

	got, err := ReadFrame(&buffer)
	if err != nil {
		t.Fatalf("ReadFrame() error = %v", err)
	}
	if !bytes.Equal(got, want) {
		t.Fatalf("ReadFrame() = %q, want %q", got, want)
	}
}

func TestReadFrameMaxSizeExceeded(t *testing.T) {
	var buffer bytes.Buffer
	var lengthBytes [4]byte
	binary.BigEndian.PutUint32(lengthBytes[:], MaxFrameSize+1)
	buffer.Write(lengthBytes[:])

	_, err := ReadFrame(&buffer)
	if err == nil {
		t.Fatal("ReadFrame() error = nil, want max size error")
	}
	if !strings.Contains(err.Error(), "exceeds max frame size") {
		t.Fatalf("ReadFrame() error = %v, want max size error", err)
	}
}

func TestWriteFramePartialWriter(t *testing.T) {
	writer := &partialWriter{limit: 2}
	want := []byte("partial frame")

	if err := WriteFrame(writer, want); err != nil {
		t.Fatalf("WriteFrame() error = %v", err)
	}

	got, err := ReadFrame(&writer.buffer)
	if err != nil {
		t.Fatalf("ReadFrame() error = %v", err)
	}
	if !bytes.Equal(got, want) {
		t.Fatalf("ReadFrame() = %q, want %q", got, want)
	}
}

func TestWriteFrameShortWriter(t *testing.T) {
	err := WriteFrame(shortWriter{}, []byte("payload"))
	if !errors.Is(err, io.ErrShortWrite) {
		t.Fatalf("WriteFrame() error = %v, want %v", err, io.ErrShortWrite)
	}
}

func TestWriteReadMessageRoundTrip(t *testing.T) {
	var buffer bytes.Buffer
	want := &media_proto.MediaRpcRequest{
		RequestId: "request-1",
		Operation: "get_pipeline_status",
		GetPipelineStatus: &media_proto.GetPipelineStatusRequest{
			PipelineId: "pipeline-1",
		},
	}

	if err := WriteMessage(&buffer, want); err != nil {
		t.Fatalf("WriteMessage() error = %v", err)
	}

	var got media_proto.MediaRpcRequest
	if err := ReadMessage(&buffer, &got); err != nil {
		t.Fatalf("ReadMessage() error = %v", err)
	}
	if got.GetRequestId() != want.GetRequestId() {
		t.Fatalf("request id = %q, want %q", got.GetRequestId(), want.GetRequestId())
	}
	if got.GetGetPipelineStatus().GetPipelineId() != "pipeline-1" {
		t.Fatalf("pipeline id = %q, want pipeline-1", got.GetGetPipelineStatus().GetPipelineId())
	}
}
