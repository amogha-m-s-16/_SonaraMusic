package com.sonara.audio;

import org.jflac.FLACDecoder;
import org.jflac.PCMProcessor;
import org.jflac.metadata.StreamInfo;
import org.jflac.util.ByteData;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;

public final class FlacDecoder {
    private FlacDecoder() {}

    public static File decodeToTempWav(File flacFile, AtomicBoolean cancelled) throws IOException {
        File tempWav = Files.createTempFile("sonara_flac_", ".wav").toFile();
        tempWav.deleteOnExit();

        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(flacFile), 65536);
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(tempWav), 65536)) {

            // Write 44-byte placeholder WAV header
            out.write(new byte[44]);

            final int[] streamParams = new int[3]; // sampleRate, channels, bitsPerSample
            final long[] dataBytesWritten = new long[1];

            FLACDecoder decoder = new FLACDecoder(in);
            decoder.addPCMProcessor(new PCMProcessor() {
                @Override
                public void processStreamInfo(StreamInfo streamInfo) {
                    streamParams[0] = streamInfo.getSampleRate();
                    streamParams[1] = streamInfo.getChannels();
                    streamParams[2] = streamInfo.getBitsPerSample();
                }

                @Override
                public void processPCM(ByteData pcm) {
                    if (cancelled != null && cancelled.get()) {
                        throw new RuntimeException("FLAC decode cancelled");
                    }
                    byte[] raw = pcm.getData();
                    int len = pcm.getLen();
                    int bps = streamParams[2];
                    try {
                        if (bps == 16) {
                            out.write(raw, 0, len);
                            dataBytesWritten[0] += len;
                        } else if (bps == 24) {
                            byte[] converted = new byte[(len / 3) * 2];
                            int j = 0;
                            for (int i = 0; i + 2 < len; i += 3) {
                                // Little-endian 24-bit -> take upper 16 bits
                                converted[j++] = raw[i + 1];
                                converted[j++] = raw[i + 2];
                            }
                            out.write(converted, 0, j);
                            dataBytesWritten[0] += j;
                        } else if (bps == 32) {
                            byte[] converted = new byte[(len / 4) * 2];
                            int j = 0;
                            for (int i = 0; i + 3 < len; i += 4) {
                                converted[j++] = raw[i + 2];
                                converted[j++] = raw[i + 3];
                            }
                            out.write(converted, 0, j);
                            dataBytesWritten[0] += j;
                        } else if (bps == 8) {
                            byte[] converted = new byte[len * 2];
                            int j = 0;
                            for (int i = 0; i < len; i++) {
                                converted[j++] = 0;
                                converted[j++] = raw[i];
                            }
                            out.write(converted, 0, j);
                            dataBytesWritten[0] += j;
                        } else {
                            out.write(raw, 0, len);
                            dataBytesWritten[0] += len;
                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
            });

            decoder.decode();
            out.flush();

            if (cancelled != null && cancelled.get()) {
                tempWav.delete();
                throw new IOException("FLAC decode cancelled");
            }

            int sampleRate = streamParams[0] > 0 ? streamParams[0] : 44100;
            int channels = streamParams[1] > 0 ? streamParams[1] : 2;
            writeWavHeader(tempWav, sampleRate, channels, 16, dataBytesWritten[0]);
            return tempWav;
        } catch (Throwable t) {
            tempWav.delete();
            if (t instanceof IOException io) throw io;
            throw new IOException("Failed to decode FLAC: " + flacFile.getName(), t);
        }
    }

    private static void writeWavHeader(File wavFile, int sampleRate, int channels, int bitsPerSample, long dataSize)
            throws IOException {
        int byteRate = sampleRate * channels * (bitsPerSample / 8);
        int blockAlign = channels * (bitsPerSample / 8);
        long chunkSize = 36 + dataSize;

        try (RandomAccessFile raf = new RandomAccessFile(wavFile, "rw")) {
            raf.seek(0);
            raf.writeBytes("RIFF");
            raf.writeInt(Integer.reverseBytes((int) chunkSize));
            raf.writeBytes("WAVE");
            raf.writeBytes("fmt ");
            raf.writeInt(Integer.reverseBytes(16)); // Subchunk1Size for PCM
            raf.writeShort(Short.reverseBytes((short) 1)); // PCM format
            raf.writeShort(Short.reverseBytes((short) channels));
            raf.writeInt(Integer.reverseBytes(sampleRate));
            raf.writeInt(Integer.reverseBytes(byteRate));
            raf.writeShort(Short.reverseBytes((short) blockAlign));
            raf.writeShort(Short.reverseBytes((short) bitsPerSample));
            raf.writeBytes("data");
            raf.writeInt(Integer.reverseBytes((int) dataSize));
        }
    }
}
