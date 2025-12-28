package demo.model;

/**
 * @author yanfucheng created on 2025-12-28
 */
public record BlockIndex(String hash, String parentHash, long height, long cumulativeWork, BlockIndex parent) {

}
