package tiktoc.task.worker;

import com.jd.platform.async.callback.ICallback;
import com.jd.platform.async.callback.IWorker;
import com.jd.platform.async.worker.WorkResult;

/**
 * 流水线worker基类
 *
 * @author huangqiang
 * @version 1.0
 */

public abstract class BaseWorker<T, V> implements IWorker<T, V>, ICallback<T, V> {

    @Override
    public void begin() {
    }

    @Override
    public void result(boolean success, T param, WorkResult<V> workResult) {
    }

    @Override
    public V defaultValue() {
        return null;
    }
}
