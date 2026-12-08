'''
    Device Simulator: publish messages sensors and subscribe relay comands
'''

import paho.mqtt.client as mqtt
import time
import json
import random
import os

BROKER = os.environ.get("MQTT_HOST", "localhost")
PORT = int(os.environ.get("MQTT_PORT", "1883"))
user = "MQTT_USER"
pwd = "MQTT_PASSWORD"
topic_pub_event = "wot/device_02/events/overheating"
topic_pub_temp = "wot/device_02/properties/temperature"
topic_pub_humd = "wot/device_02/properties/humidity"
topic_pub_relay = "wot/device_02/properties/relayState"
topic_sub_relay = "wot/device_02/actions/setRelay"

relay_state = "off"

def on_connect(client, userdata, flags, rc):
    if rc == 0:
        print("Connected MQTT Broker")
        client.subscribe(topic_sub_relay, qos=1)
        client.publish(topic_pub_relay, json.dumps(relay_state), qos=0, retain=True)
        print(f"Publish: message = {json.dumps(relay_state)}, topic = {topic_pub_relay}")
    else:
        print("Connection failure")

def on_message(client, userdata, msg):
    global relay_state

    if msg.topic != topic_sub_relay:
        return

    try:
        command = json.loads(msg.payload.decode("utf-8"))
    except (json.JSONDecodeError, UnicodeDecodeError):
        print("Invalid JSON command")
        return

    if command not in ["on", "off"]:
        print(f"Invalid relay command: {command}")
        return

    relay_state = command
    print(f"[Relay] State: {relay_state}")
    client.publish(topic_pub_relay, json.dumps(relay_state), qos=0, retain=True)
    print(f"Publish: message = {json.dumps(relay_state)}, topic = {topic_pub_relay}")

client = mqtt.Client()
client.username_pw_set(user, pwd)

client.on_connect = on_connect
client.on_message = on_message

client.connect(BROKER, PORT, keepalive=60)

client.loop_start()

try:
    random.seed(1, 2)
    overheating = False
    while True:
        time.sleep(10)
        # =====================================================
        # Property: Temperature
        # =====================================================
        temperature = round(random.uniform(0.0, 50.0),1)
        json_message_temp = json.dumps(temperature)
        info = client.publish(topic_pub_temp,json_message_temp,qos=0,retain=True)
        info.wait_for_publish(timeout=1)
        if info.rc == mqtt.MQTT_ERR_SUCCESS:
            print(f"Publish: message = {json_message_temp}, "f"topic = {topic_pub_temp}")
        else:
            print(f"Publish: failure = (rc={info.rc})")

        # =====================================================
        # Event: Overheating
        # =====================================================
        is_overheating = temperature > 40.0
        if is_overheating and not overheating:
            json_message_event = json.dumps(temperature)
            info = client.publish(topic_pub_event,json_message_event,qos=0,retain=False)
            info.wait_for_publish(timeout=1)
            if info.rc == mqtt.MQTT_ERR_SUCCESS:
                print(f"Publish: message = {json_message_event}, "f"topic = {topic_pub_event}")
            else:
                print(f"Publish: failure = (rc={info.rc})")

        overheating = is_overheating

        # =====================================================
        # Property: Humidity
        # =====================================================
        humidity = 100.0 - (temperature * 2.0)
        noise = random.uniform(-5.0, 5.0)
        humidity = round(max(0.0,min(100.0, humidity + noise)),1)
        json_message_humd = json.dumps(humidity)
        info = client.publish(topic_pub_humd,json_message_humd,qos=0,retain=True)
        info.wait_for_publish(timeout=1)
        if info.rc == mqtt.MQTT_ERR_SUCCESS:
            print(f"Publish: message = {json_message_humd}, "f"topic = {topic_pub_humd}")
        else:
            print(f"Publish: failure = (rc={info.rc})")

except KeyboardInterrupt:
    print("\nFinishing MQTT client...")
    client.disconnect()
    client.loop_stop()
