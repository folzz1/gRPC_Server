package org.example.repository;

import io.tarantool.client.box.TarantoolBoxClient;
import io.tarantool.client.factory.TarantoolFactory;
import io.tarantool.mapping.TarantoolResponse;
import io.tarantool.pool.InstanceConnectionGroup;

import java.util.Base64;
import java.util.Collections;

public class TarantoolKvRepository {

    private final TarantoolBoxClient client;

    public TarantoolKvRepository() throws Exception {
        String host = System.getenv().getOrDefault("TARANTOOL_HOST", "localhost");
        int port = Integer.parseInt(System.getenv().getOrDefault("TARANTOOL_PORT", "3301"));
        String user = System.getenv().getOrDefault("TARANTOOL_USER", "app");
        String password = System.getenv().getOrDefault("TARANTOOL_PASSWORD", "app");

        InstanceConnectionGroup group = InstanceConnectionGroup.builder()
                .withHost(host)
                .withPort(port)
                .withUser(user)
                .withPassword(password)
                .build();

        this.client = TarantoolFactory.box()
                .withGroups(Collections.singletonList(group))
                .build();
    }

    public TarantoolResponse<?> put(String key, byte[] value) {
        String lua;

        if (value == null) {
            lua = "return {'__PUT_OK__'}; " +
                    "box.space.KV:replace({'" + escapeLua(key) + "', nil})";
            // лучше без ; return first? нет, нужно вернуть после replace
            lua = "box.space.KV:replace({'" + escapeLua(key) + "', nil}); return {'__PUT_OK__'}";
        } else {
            String base64 = Base64.getEncoder().encodeToString(value);
            lua =
                    "local digest = require('digest') " +
                            "local vb = require('varbinary') " +
                            "box.space.KV:replace({'" + escapeLua(key) + "', vb.new(digest.base64_decode('" + base64 + "'))}); " +
                            "return {'__PUT_OK__'}";
        }

        return client.eval(lua).join();
    }

    public TarantoolResponse<?> get(String key) {
        String lua =
                "local digest = require('digest') " +
                        "local t = box.space.KV:get('" + escapeLua(key) + "') " +
                        "if t == nil then return {'__NOT_FOUND__'} end " +
                        "if t[2] == nil then return {'__FOUND_NULL__'} end " +
                        "return {'__FOUND_VALUE__', digest.base64_encode(tostring(t[2]))}";

        return client.eval(lua).join();
    }

    public TarantoolResponse<?> delete(String key) {
        String lua =
                "local t = box.space.KV:delete('" + escapeLua(key) + "') " +
                        "if t == nil then return {'__NOT_FOUND__'} end " +
                        "return {'__DELETED__'}";

        return client.eval(lua).join();
    }

    public TarantoolResponse<?> count() {
        String lua =
                "return {'__COUNT__', tostring(box.space.KV:count())}";

        return client.eval(lua).join();
    }

    public TarantoolResponse<?> range(String from, String to) {
        String lua =
                "local digest = require('digest') " +
                        "local res = {} " +
                        "for _, t in box.space.KV.index.primary:pairs({'" + escapeLua(from) + "'}, {iterator = 'GE'}) do " +
                        "    if t[1] > '" + escapeLua(to) + "' then break end " +
                        "    if t[2] == nil then " +
                        "        table.insert(res, {t[1], '__NULL__'}) " +
                        "    else " +
                        "        table.insert(res, {t[1], '__VALUE__', digest.base64_encode(tostring(t[2]))}) " +
                        "    end " +
                        "end " +
                        "return res";

        return client.eval(lua).join();
    }

    private String escapeLua(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("'", "\\'");
    }
}