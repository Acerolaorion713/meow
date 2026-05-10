package frame_rpc

import (
	"bytes"
	"encoding/binary"
	"strings"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/media_proto"
)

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
