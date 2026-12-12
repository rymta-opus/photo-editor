"""Просте навантажувальне тестування API: N запитів з паралельністю C."""
import asyncio, statistics, sys, time
import httpx

BASE = "http://127.0.0.1:8000"
H = {"X-Api-Key": "dev-key", "X-Device-Id": "load-test-device"}
IMG = open(sys.argv[1], "rb").read()

async def run(name, n, conc, make):
    sem = asyncio.Semaphore(conc); times = []; codes = {}
    async with httpx.AsyncClient(base_url=BASE, headers=H, timeout=30) as c:
        async def one(i):
            async with sem:
                t = time.perf_counter(); r = await make(c, i)
                times.append((time.perf_counter() - t) * 1000)
                codes[r.status_code] = codes.get(r.status_code, 0) + 1
        t0 = time.perf_counter()
        await asyncio.gather(*(one(i) for i in range(n)))
        total = time.perf_counter() - t0
    times.sort()
    print(f"{name}: {n} запитів, паралельно {conc}, коди {codes}, "
          f"сер. {statistics.mean(times):.1f} мс, p95 {times[int(n*0.95)-1]:.1f} мс, "
          f"{n/total:.0f} запит/с")

async def main():
    await run("POST /api/photos", 100, 10, lambda c, i: c.post("/api/photos",
        files={"file": ("a.jpg", IMG, "image/jpeg")},
        data={"media_id": 5000 + i, "name": f"IMG_{i}.jpg", "date_added": 1765527300 + i}))
    await run("GET /api/photos", 500, 20, lambda c, i: c.get("/api/photos", params={"limit": 50}))
    await run("GET /api/photos/{id}/file", 300, 20, lambda c, i: c.get(f"/api/photos/{2 + i % 100}/file"))

asyncio.run(main())
