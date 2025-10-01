package tiktoc.common.util;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import com.esotericsoftware.kryo.util.Pool;
import lombok.extern.slf4j.Slf4j;
import tiktoc.common.dto.message.*;

import java.io.ByteArrayOutputStream;
import java.util.*;

/**
 * 序列化器
 *
 * @author huangqiang 2025/4/26 下午8:11
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class KryoSerializer {
    // 为所有需要序列化的类分配唯一的、固定的 ID
    private static final int ID_STRING = 10;
    private static final int ID_INTEGER = 11;
    private static final int ID_LONG = 12;
    private static final int ID_ARRAYLIST = 13;
    private static final int ID_LINKED_LIST = 14;
    private static final int ID_HASHMAP = 15;
    private static final int ID_HASHSET = 16;
    private static final int ID_BROADCAST_LIVE_ROOM_PAYLOAD = 17;
    private static final int ID_PUSH_MEMBERS_REQ = 18;
    private static final int ID_BROADCAST_VIDEO_ROOM_PAYLOAD = 19;
    private static final int ID_BATCH_BROADCAST_LIVE_ROOM_REQ = 20;
    private static final int ID_BATCH_BROADCAST_VIDEO_ROOM_REQ = 21;
    private static final int ID_BROADCAST_LIVE_ROOM_REQ = 22;
    private static final int ID_BROADCAST_VIDEO_ROOM_REQ = 23;
    private static final int ID_DATE = 24;
    /**
     * Kryo 实例池。
     * softReferences=true: 允许GC在内存不足时回收池中对象。
     * maximumCapacity=8: 池中最多保留8个Kryo实例。
     */
    private static final Pool<Kryo> kryoPool = new Pool<>(true, false, 8) {
        @Override
        protected Kryo create() {
            Kryo kryo = new Kryo();
            kryo.setRegistrationRequired(true);
            kryo.register(String.class, ID_STRING);
            kryo.register(ArrayList.class, ID_ARRAYLIST);
            kryo.register(BroadcastLiveRoomPayload.class, ID_BROADCAST_LIVE_ROOM_PAYLOAD);
            kryo.register(BroadcastVideoRoomPayload.class, ID_BROADCAST_VIDEO_ROOM_PAYLOAD);
            kryo.register(PushMembersReq.class, ID_PUSH_MEMBERS_REQ);
            kryo.register(LinkedList.class, ID_LINKED_LIST);
            kryo.register(Integer.class, ID_INTEGER);
            kryo.register(HashMap.class, ID_HASHMAP);
            kryo.register(Long.class, ID_LONG);
            kryo.register(HashSet.class, ID_HASHSET);
            kryo.register(BatchBroadcastLiveRoomReq.class, ID_BATCH_BROADCAST_LIVE_ROOM_REQ);
            kryo.register(BatchBroadcastVideoRoomReq.class, ID_BATCH_BROADCAST_VIDEO_ROOM_REQ);
            kryo.register(BroadcastLiveRoomReq.class, ID_BROADCAST_LIVE_ROOM_REQ);
            kryo.register(BroadcastVideoRoomReq.class, ID_BROADCAST_VIDEO_ROOM_REQ);
            kryo.register(Date.class, ID_DATE);
            return kryo;
        }
    };
    private static final Pool<Output> outputPool = new Pool<>(true, false, 16) {
        @Override
        protected Output create() {
            // 初始缓冲区大小 1024, -1 表示无限制增长
            return new Output(1024, -1);
        }
    };
    private static final Pool<Input> inputPool = new Pool<>(true, false, 16) {
        @Override
        protected Input create() {
            return new Input();
        }
    };

    /**
     * 私有构造函数，防止实例化
     */
    private KryoSerializer() {
    }

    /**
     * 序列化对象
     *
     * @param obj 要序列化的对象
     * @return byte[] 序列化后的字节数组
     * @throws IllegalArgumentException 如果尝试序列化的对象或其内部包含的对象的类未注册
     */
    public static byte[] serialize(Object obj) {
        Kryo kryo = kryoPool.obtain();
        Output output = outputPool.obtain();
        try (ByteArrayOutputStream stream = new ByteArrayOutputStream()) {
            output.setOutputStream(stream);
            kryo.writeObjectOrNull(output, obj, obj != null ? obj.getClass() : null);
            output.flush();
            return stream.toByteArray();

        } catch (Exception e) {
            // 未注册的类抛出异常
            log.warn("Kryo serialization failed: {}", e.getMessage());
        } finally {
            kryoPool.free(kryo);
            outputPool.free(output);
        }
        return new byte[0];
    }

    /**
     * 反序列化对象
     *
     * @param data  字节数组
     * @param clazz 目标对象的 Class (用于顶层对象类型确认)
     * @param <T>   目标类型
     * @return 反序列化后的对象
     * @throws IllegalArgumentException 如果字节流中的类 ID 未注册，或数据损坏
     */
    public static <T> T deserialize(byte[] data, Class<T> clazz) {
        if (data == null || data.length == 0) {
            return null;
        }
        Kryo kryo = kryoPool.obtain();
        Input input = inputPool.obtain();
        try {
            input.setBuffer(data);
            return kryo.readObjectOrNull(input, clazz);

        } catch (Exception e) {
            // 未注册，或数据格式错误抛异常
            log.warn("Kryo deserialization failed: {}", e.getMessage());
        } finally {
            kryoPool.free(kryo);
            inputPool.free(input);
        }
        return null;
    }
}
