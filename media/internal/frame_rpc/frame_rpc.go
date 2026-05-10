package frame_rpc

import (
	"encoding/binary"
	"fmt"
	"io"

	"google.golang.org/protobuf/proto"
)

const MaxFrameSize = 4 * 1024 * 1024

func ReadFrame(reader io.Reader) ([]byte, error) {
	var lengthBytes [4]byte
	if _, err := io.ReadFull(reader, lengthBytes[:]); err != nil {
		return nil, err
	}

	length := binary.BigEndian.Uint32(lengthBytes[:])
	if length > MaxFrameSize {
		return nil, fmt.Errorf("frame size %d exceeds max frame size %d", length, MaxFrameSize)
	}

	frame := make([]byte, length)
	if _, err := io.ReadFull(reader, frame); err != nil {
		return nil, err
	}
	return frame, nil
}

func WriteFrame(writer io.Writer, frame []byte) error {
	if len(frame) > MaxFrameSize {
		return fmt.Errorf("frame size %d exceeds max frame size %d", len(frame), MaxFrameSize)
	}

	var lengthBytes [4]byte
	binary.BigEndian.PutUint32(lengthBytes[:], uint32(len(frame)))
	if err := writeFull(writer, lengthBytes[:]); err != nil {
		return err
	}
	return writeFull(writer, frame)
}

func writeFull(writer io.Writer, data []byte) error {
	for len(data) > 0 {
		n, err := writer.Write(data)
		if n > 0 {
			data = data[n:]
		}
		if err != nil {
			if len(data) > 0 {
				return fmt.Errorf("short frame write: %w", err)
			}
			return err
		}
		if n == 0 {
			return io.ErrShortWrite
		}
	}
	return nil
}

func ReadMessage(reader io.Reader, message proto.Message) error {
	frame, err := ReadFrame(reader)
	if err != nil {
		return err
	}
	return proto.Unmarshal(frame, message)
}

func WriteMessage(writer io.Writer, message proto.Message) error {
	frame, err := proto.Marshal(message)
	if err != nil {
		return err
	}
	return WriteFrame(writer, frame)
}
