'''
    Application publish messages to Bob agent via terminal
'''

import paho.mqtt.client as mqtt
import time
import json
import os
import re

BROKER = os.environ.get("MQTT_HOST", "localhost")
PORT = int(os.environ.get("MQTT_PORT", "1883"))
user = "MQTT_USER"
pwd = "MQTT_PASSWORD"
TOPIC_PUBLISH = "wot/agents/bob"

# Callback: conexão estabelecida com o broker
def on_connect(client, userdata, flags, rc):
    if rc == 0:
        print("Connected MQTT Broker")
    else:
        print(f"Conection failure...")

def on_message(client, userdata, msg):
    pass

client = mqtt.Client()
client.username_pw_set(user, pwd)

client.on_connect = on_connect
client.on_message = on_message

client.connect(BROKER, PORT, 60)

client.loop_start()

try:
    while (True):
        time.sleep(2)
        goal = input("Enter goal for Bob (e.g. light_on): ").strip()
        if not re.fullmatch(r"[a-z][A-Za-z0-9_]*", goal):
            print("Expected one goal identifier")
            continue
        message = {"goal": goal}
        json_message = json.dumps(message)
        info = client.publish(TOPIC_PUBLISH, json_message)
        info.wait_for_publish(timeout=1)
        if info.rc == mqtt.MQTT_ERR_SUCCESS:
            print(f"Publish: message = {json_message}, topic = {TOPIC_PUBLISH}")
        else:
            print(f"Publish: failure = (rc={info.rc})")
except KeyboardInterrupt:
    print("\nFinishing MQTT client...")
    client.disconnect()
    client.loop_stop()
