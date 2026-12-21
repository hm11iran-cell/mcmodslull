package dev.pipboy.pixelated.radio;

import java.io.IOException;

/** Opens the right decoder from the real header (not the extension). Throws IOException with a readable reason. */
public final class DecoderFactory {
    private DecoderFactory() {}

    public static AudioDecoder open(Track t) throws IOException {
        Sniffer.Kind k = Sniffer.sniff(t.file());
        return switch (k) {
            case OGG -> new OggDecoder(t.file());
            case MP3 -> new Mp3Decoder(t.file(), t.durationMs);
            case WAV -> new WavDecoder(t.file());
            case FLAC -> throw new IOException("FLAC is not supported in this build");
            default -> throw new IOException("not a recognised audio file");
        };
    }
}
