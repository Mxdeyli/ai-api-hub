package cn.zhilian.hub.common;

public class BizException extends RuntimeException {
    public final int status;
    public BizException(int status, String message) {
        super(message);
        this.status = status;
    }
    public static void require(boolean valid, int status, String message) {
        if (!valid) throw new BizException(status,message);
    }
}
