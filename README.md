# gRPC KV Server (Tarantool)

Простой gRPC key-value сервер на Java + Tarantool.

## Запуск

```bash
git clone https://github.com/folzz1/gRPC_Server
cd gRPC_Server

docker-compose up --build
```
## Методы

### PUT
rpc Put(PutRequest) returns (PutResponse);
### GET
rpc Get(GetRequest) returns (GetResponse);
### DELETE
rpc Delete(DeleteRequest) returns (DeleteResponse);
### COUNT
rpc Count(CountRequest) returns (CountResponse);
### RANGE
rpc Range(RangeRequest) returns (stream RangeResponse);