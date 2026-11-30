import asyncio
import json
import platform
import time
from collections import Counter
from dataclasses import dataclass

import websockets
from websockets.asyncio.client import connect
from websockets.asyncio.server import serve

"""
Banc de transport isolé. Le courtier n'a accès qu'au signal opaque et la TV
doit demander à l'autorité les commandes éligibles. Aucun compte ni appareil
réel n'intervient. L'injection FCM reproduit seulement le callback applicatif.
"""


@dataclass
class Command:
    """Commande synthétique, indépendante de l'abonnement au courtier."""

    device: str
    generation: int
    sequence: int
    expires: float
    revoked: bool = False


class Authority:
    """Source durable simulée et filtre faisant foi pour les actions TV."""

    def __init__(self):
        """Initialise le journal et l'horloge de test."""
        self.log = []
        self.pulls = Counter()
        self.now = 0

    async def pending(self, device, generation, last):
        """Applique tous les contrôles de la fixture avant de proposer des commandes."""
        self.pulls[device] += 1
        return [
            cmd.sequence for cmd in self.log
            if cmd.device == device and cmd.generation == generation
            and cmd.sequence > last and not cmd.revoked and cmd.expires > self.now
        ]


class Receiver:
    """Client synthétique réveillé par événement ou par un geste local."""

    def __init__(self, authority, device, generation):
        """Initialise l'identité, ainsi que les curseurs indépendants."""
        self.authority = authority
        self.device = device
        self.generation = generation
        self.last = 0
        self.seen = set()
        self.applied = []

    async def recover(self):
        """Relit une fois les commandes validées, éventuellement sans résultat."""
        for sequence in await self.authority.pending(self.device, self.generation, self.last):
            self.applied.append(sequence)
            self.last = sequence

    async def hint(self, event, awake=True):
        """Ignore les indices déjà vus et les transitions sans TV active."""
        if not awake or event in self.seen:
            return
        self.seen.add(event)
        await self.recover()


async def run():
    """Exécute le test de routage, l'essai au repos et les scénarios de reprise."""
    authority = Authority()
    television = Receiver(authority, 'tv-a', 1)
    callbacks = Receiver(authority, 'tv-a', 1)
    listeners = {}
    message_count = Counter()
    status = []
    metrics = []

    async def subscribe(socket):
        """Authentifie deux identités fictives puis enregistre la session."""
        if socket.request.path == '/a' and socket.request.headers.get('Authorization') == 'Synthetic one':
            audience = ('tv-a', 1)
        elif socket.request.path == '/b' and socket.request.headers.get('Authorization') == 'Synthetic two':
            audience = ('tv-b', 1)
        else:
            await socket.close(code=1008)
            return
        listeners[audience] = socket
        await socket.send('ready')
        try:
            await socket.wait_closed()
        finally:
            if listeners.get(audience) is socket:
                del listeners[audience]

    async def emit(device, generation, event):
        """Adresse un indice opaque à une session, sans lecture du journal."""
        subscriber = listeners.get((device, generation))
        if subscriber is not None:
            await subscriber.send(json.dumps({'hint': event}))
            message_count[device] += 1

    async with serve(subscribe, '127.0.0.1', 0, ping_interval=None) as service:
        port = service.sockets[0].getsockname()[1]
        address = f'ws://127.0.0.1:{port}'
        async with (
            connect(address + '/a', additional_headers={'Authorization': 'Synthetic one'}, ping_interval=None) as tv,
            connect(address + '/b', additional_headers={'Authorization': 'Synthetic two'}, ping_interval=None) as other,
        ):
            assert await tv.recv() == await other.recv() == 'ready'
            async with connect(address + '/a', ping_interval=None) as unauthorized:
                try:
                    await unauthorized.recv()
                    raise AssertionError('Abonnement accordé sans preuve')
                except websockets.exceptions.ConnectionClosedError as exc:
                    assert exc.rcvd.code == 1008
            status.append('unauthorized-subscription')

            started_idle = time.perf_counter()
            await asyncio.sleep(5)
            idle_seconds = time.perf_counter() - started_idle
            assert not authority.pulls and not message_count

            for sequence in range(1, 101):
                authority.log.append(Command('tv-a', 1, sequence, 100))
                started = time.perf_counter_ns()
                await emit('tv-a', 1, sequence)
                payload = json.loads(await asyncio.wait_for(tv.recv(), 1))
                await television.hint(payload['hint'])
                assert television.last == sequence
                metrics.append((time.perf_counter_ns() - started) / 1_000_000)
            await emit('tv-a', 2, 101)
            for untouched in (other, tv):
                try:
                    await asyncio.wait_for(untouched.recv(), 0.05)
                    raise AssertionError('Routage incorrect')
                except TimeoutError:
                    pass
            assert message_count == {'tv-a': 100}
            status.extend(['destination-isolation', 'generation-isolation'])

            await emit('tv-a', 1, 100)
            await television.hint(json.loads(await tv.recv())['hint'])
            assert authority.pulls['tv-a'] == 100
            status.append('dedup')
        authority.log.extend([
            Command('tv-a', 1, 101, 100, revoked=True),
            Command('tv-a', 1, 102, 1),
            Command('tv-a', 2, 103, 100),
            Command('tv-b', 1, 104, 100),
            Command('tv-a', 1, 105, 100),
        ])
        authority.now = 5
        await television.hint(105, awake=False)
        assert authority.pulls['tv-a'] == 100
        status.append('sleep-hint-ignored')
        async with connect(address + '/a', additional_headers={'Authorization': 'Synthetic one'}, ping_interval=None) as tv:
            assert await tv.recv() == 'ready'
            await television.recover()
            assert television.applied[-2:] == [100, 105]
            await emit('tv-a', 1, 103)
            await television.hint(json.loads(await tv.recv())['hint'])
            assert television.applied[-2:] == [100, 105]
        status.extend(['disconnect-missed-hint-recovery', 'expiry', 'revocation', 'reorder'])

    await callbacks.hint(105, awake=False)
    assert not callbacks.applied
    await callbacks.hint(105)
    await callbacks.hint(105)
    assert callbacks.applied == [*range(1, 101), 105]
    status.append('injected-callback-loss-sleep-and-duplicate')
    return {
        'python': platform.python_version(),
        'websockets': websockets.__version__,
        'scenariosPass': status,
        'idle': {'seconds': round(idle_seconds, 3), 'authorityPulls': 0, 'applicationMessages': 0},
        'loopbackSignalToAuthorityReadMs': [round(x, 4) for x in metrics],
    }


if __name__ == '__main__':
    print(json.dumps(asyncio.run(run()), indent=2))
